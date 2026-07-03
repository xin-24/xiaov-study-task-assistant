package com.example.xiaovtask.repository;

import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.constant.FocusSessionStatus;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.constant.TaskOperationType;
import com.example.xiaovtask.data.local.DBHelper;
import com.example.xiaovtask.data.local.FocusSessionDao;
import com.example.xiaovtask.data.local.TaskDao;
import com.example.xiaovtask.data.local.TaskOperationDao;
import com.example.xiaovtask.model.FocusSession;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.TaskOperationRecord;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.FocusDurationCalculator;
import com.example.xiaovtask.util.TaskMutationPolicy;

import java.util.List;

/**
 * 以 SQLite 会话记录为专注事实源。Handler 仅在 UI 层刷新倒计时，不参与时长计算。
 */
public class SqliteFocusRepository implements FocusRepository {
    private final DBHelper dbHelper;
    private final FocusSessionDao focusSessionDao;
    private final TaskDao taskDao;
    private final TaskOperationDao taskOperationDao;
    private final AppExecutors appExecutors;
    private final FocusDurationCalculator durationCalculator;

    public SqliteFocusRepository(
            DBHelper dbHelper,
            FocusSessionDao focusSessionDao,
            TaskDao taskDao,
            TaskOperationDao taskOperationDao,
            AppExecutors appExecutors,
            FocusDurationCalculator durationCalculator
    ) {
        this.dbHelper = dbHelper;
        this.focusSessionDao = focusSessionDao;
        this.taskDao = taskDao;
        this.taskOperationDao = taskOperationDao;
        this.appExecutors = appExecutors;
        this.durationCalculator = durationCalculator;
    }

    @Override
    public void startFocusSession(long cardId, int plannedMinutes, AppCallback<FocusSession> callback) {
        startFocusSession(cardId, plannedMinutes, 0L, null, callback);
    }

    @Override
    public void startFocusSession(
            long cardId,
            int plannedMinutes,
            long expectedUpdatedAt,
            String operationId,
            AppCallback<FocusSession> callback
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> startSession(
                cardId, plannedMinutes, expectedUpdatedAt, operationId, callback
        ));
    }

    @Override
    public void getActiveFocusSession(AppCallback<FocusSession> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> {
            SQLiteDatabase db = null;
            boolean transactionStarted = false;
            try {
                db = dbHelper.getWritableDatabase();
                db.beginTransaction();
                transactionStarted = true;
                FocusSession session = focusSessionDao.getActiveSession(db);
                if (session != null && !canRestoreFocus(session, db)) {
                    finishPersistedSession(db, session, false, System.currentTimeMillis());
                    session = null;
                }
                db.setTransactionSuccessful();
                FocusSession activeSession = session;
                appExecutors.mainThread(() -> callback.onResult(activeSession == null
                        ? AppResult.empty(null)
                        : AppResult.success(activeSession)));
            } catch (Exception exception) {
                reportError("getActiveFocusSession", exception, callback);
            } finally {
                endTransactionSafely(db, transactionStarted);
            }
        });
    }

    @Override
    public void getFocusHistory(AppCallback<List<FocusSession>> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> {
            try {
                List<FocusSession> sessions = focusSessionDao.queryAllSessions(
                        dbHelper.getReadableDatabase()
                );
                appExecutors.mainThread(() -> callback.onResult(sessions.isEmpty()
                        ? AppResult.empty(null)
                        : AppResult.success(sessions)));
            } catch (Exception exception) {
                Log.e(AppConstants.TAG, "Focus operation failed: getFocusHistory", exception);
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("getFocusHistory failed", exception)
                ));
            }
        });
    }

    @Override
    public void pauseFocusSession(long sessionId, AppCallback<FocusSession> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> updatePausedState(sessionId, true, callback));
    }

    @Override
    public void resumeFocusSession(long sessionId, AppCallback<FocusSession> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> updatePausedState(sessionId, false, callback));
    }

    @Override
    public void finishFocusSession(long sessionId, boolean completed, AppCallback<FocusSession> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> finishSession(sessionId, completed, callback));
    }

    private void startSession(
            long cardId,
            int plannedMinutes,
            long expectedUpdatedAt,
            String operationId,
            AppCallback<FocusSession> callback
    ) {
        if (plannedMinutes <= 0) {
            reportInvalidState("FOCUS_INVALID_DURATION", callback);
            return;
        }

        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        try {
            db = dbHelper.getWritableDatabase();
            db.beginTransaction();
            transactionStarted = true;

            TaskOperationRecord replay = taskOperationDao.getById(db, operationId);
            if (replay != null) {
                if (!TaskOperationType.START_FOCUS.equals(replay.getActionType())) {
                    reportInvalidState("OPERATION_ID_CONFLICT", callback);
                    return;
                }
                FocusSession replaySession = focusSessionDao.getSessionById(db, replay.getTargetId());
                if (replaySession == null) {
                    reportInvalidState("FOCUS_SESSION_UNAVAILABLE", callback);
                    return;
                }
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(replaySession)));
                return;
            }

            if (focusSessionDao.getActiveSession(db) != null) {
                reportInvalidState("FOCUS_ALREADY_ACTIVE", callback);
                return;
            }

            LearningActionCard card = taskDao.getCardById(db, cardId);
            if (!canStartFocus(card)) {
                reportInvalidState("FOCUS_TASK_UNAVAILABLE", callback);
                return;
            }
            if (!TaskMutationPolicy.versionMatches(card.getUpdatedAt(), expectedUpdatedAt)) {
                reportInvalidState("TASK_STATE_CHANGED", callback);
                return;
            }

            long now = System.currentTimeMillis();
            if (TaskStatus.TODO.equals(card.getStatus())) {
                taskDao.updateStatus(db, cardId, TaskStatus.DOING, now);
            }
            FocusSession source = new FocusSession(
                    0L,
                    cardId,
                    now,
                    null,
                    plannedMinutes,
                    0,
                    FocusSessionStatus.RUNNING,
                    null,
                    0L
            );
            long sessionId = focusSessionDao.insertSession(db, source);
            taskOperationDao.insertSuccess(
                    db, operationId, TaskOperationType.START_FOCUS, sessionId,
                    plannedMinutes, "FOCUS_STARTED", now
            );
            db.setTransactionSuccessful();
            FocusSession savedSession = new FocusSession(
                    sessionId,
                    cardId,
                    now,
                    null,
                    plannedMinutes,
                    0,
                    FocusSessionStatus.RUNNING,
                    null,
                    0L
            );
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(savedSession)));
        } catch (Exception exception) {
            reportError("startFocusSession", exception, callback);
        } finally {
            endTransactionSafely(db, transactionStarted);
        }
    }

    private void updatePausedState(
            long sessionId,
            boolean pause,
            AppCallback<FocusSession> callback
    ) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        try {
            db = dbHelper.getWritableDatabase();
            db.beginTransaction();
            transactionStarted = true;
            FocusSession session = focusSessionDao.getSessionById(db, sessionId);
            if (!isExpectedState(session, pause ? FocusSessionStatus.RUNNING : FocusSessionStatus.PAUSED)) {
                reportInvalidState("FOCUS_SESSION_UNAVAILABLE", callback);
                return;
            }

            long now = System.currentTimeMillis();
            if (pause) {
                focusSessionDao.pauseSession(db, sessionId, now);
            } else {
                focusSessionDao.resumeSession(db, session, now);
            }
            FocusSession updatedSession = focusSessionDao.getSessionById(db, sessionId);
            db.setTransactionSuccessful();
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(updatedSession)));
        } catch (Exception exception) {
            reportError(pause ? "pauseFocusSession" : "resumeFocusSession", exception, callback);
        } finally {
            endTransactionSafely(db, transactionStarted);
        }
    }

    private void finishSession(long sessionId, boolean completed, AppCallback<FocusSession> callback) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        try {
            db = dbHelper.getWritableDatabase();
            db.beginTransaction();
            transactionStarted = true;
            FocusSession session = focusSessionDao.getSessionById(db, sessionId);
            if (!isActiveSession(session)) {
                reportInvalidState("FOCUS_SESSION_UNAVAILABLE", callback);
                return;
            }

            long endTime = System.currentTimeMillis();
            FocusSession updatedSession = finishPersistedSession(db, session, completed, endTime);
            db.setTransactionSuccessful();
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(updatedSession)));
        } catch (Exception exception) {
            reportError("finishFocusSession", exception, callback);
        } finally {
            endTransactionSafely(db, transactionStarted);
        }
    }

    private boolean canStartFocus(LearningActionCard card) {
        if (card == null || System.currentTimeMillis() >= card.getDeadline()) {
            return false;
        }
        return TaskStatus.TODO.equals(card.getStatus()) || TaskStatus.DOING.equals(card.getStatus());
    }

    private boolean canRestoreFocus(FocusSession session, SQLiteDatabase db) {
        LearningActionCard card = taskDao.getCardById(db, session.getCardId());
        return canStartFocus(card);
    }

    private boolean isExpectedState(FocusSession session, String expectedStatus) {
        return session != null && expectedStatus.equals(session.getStatus());
    }

    private boolean isActiveSession(FocusSession session) {
        return session != null && (FocusSessionStatus.RUNNING.equals(session.getStatus())
                || FocusSessionStatus.PAUSED.equals(session.getStatus()));
    }

    private FocusSession finishPersistedSession(
            SQLiteDatabase db,
            FocusSession session,
            boolean completed,
            long endTime
    ) {
        long pausedDuration = durationCalculator.calculatePausedDuration(session, endTime);
        int actualMinutes = durationCalculator.calculateActualMinutes(session, endTime, pausedDuration);
        focusSessionDao.finishSession(
                db,
                session.getId(),
                endTime,
                actualMinutes,
                completed ? FocusSessionStatus.COMPLETED : FocusSessionStatus.CANCELED,
                pausedDuration
        );
        taskDao.updateLastProgressAt(db, session.getCardId(), endTime);
        return focusSessionDao.getSessionById(db, session.getId());
    }

    private void reportInvalidState(String code, AppCallback<FocusSession> callback) {
        Log.w(AppConstants.TAG, "Focus session rejected: " + code);
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(
                code,
                new IllegalStateException(code)
        )));
    }

    private void reportError(String operation, Exception exception, AppCallback<FocusSession> callback) {
        Log.e(AppConstants.TAG, operation + " failed", exception);
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(null, exception)));
    }

    private void endTransactionSafely(SQLiteDatabase db, boolean transactionStarted) {
        if (db == null || !transactionStarted) {
            return;
        }
        try {
            db.endTransaction();
        } catch (Exception exception) {
            Log.e(AppConstants.TAG, "Failed to end focus transaction", exception);
        }
    }
}
