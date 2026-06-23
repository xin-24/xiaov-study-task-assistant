package com.example.xiaovtask.repository;

import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.FocusSessionStatus;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.data.local.DBHelper;
import com.example.xiaovtask.data.local.FocusSessionDao;
import com.example.xiaovtask.data.local.ReminderDao;
import com.example.xiaovtask.data.local.SubTaskDao;
import com.example.xiaovtask.data.local.TaskDao;
import com.example.xiaovtask.model.AvailabilityResult;
import com.example.xiaovtask.model.DeleteCardResult;
import com.example.xiaovtask.model.FocusSession;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.model.SaveCardResult;
import com.example.xiaovtask.model.ScheduleResult;
import com.example.xiaovtask.model.SubTask;
import com.example.xiaovtask.service.reminder.ReminderScheduler;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.FocusDurationCalculator;

import java.util.ArrayList;
import java.util.List;

public class SqliteTaskRepository implements TaskRepository {
    private final DBHelper dbHelper;
    private final TaskDao taskDao;
    private final SubTaskDao subTaskDao;
    private final ReminderDao reminderDao;
    private final FocusSessionDao focusSessionDao;
    private final ReminderScheduler reminderScheduler;
    private final AppExecutors appExecutors;
    private final FocusDurationCalculator focusDurationCalculator;

    public SqliteTaskRepository(
            DBHelper dbHelper,
            TaskDao taskDao,
            SubTaskDao subTaskDao,
            ReminderDao reminderDao,
            FocusSessionDao focusSessionDao,
            ReminderScheduler reminderScheduler,
            AppExecutors appExecutors,
            FocusDurationCalculator focusDurationCalculator
    ) {
        this.dbHelper = dbHelper;
        this.taskDao = taskDao;
        this.subTaskDao = subTaskDao;
        this.reminderDao = reminderDao;
        this.focusSessionDao = focusSessionDao;
        this.reminderScheduler = reminderScheduler;
        this.appExecutors = appExecutors;
        this.focusDurationCalculator = focusDurationCalculator;
    }

    @Override
    public void getAllTasks(AppCallback<List<LearningActionCard>> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> {
            try {
                SQLiteDatabase db = dbHelper.getWritableDatabase();
                taskDao.updateExpiredActiveTasksToEnded(db, System.currentTimeMillis(), System.currentTimeMillis());
                List<LearningActionCard> cards = taskDao.queryAllCards(db);
                if (cards.isEmpty()) {
                    appExecutors.mainThread(() -> callback.onResult(AppResult.empty("暂无学习任务")));
                    return;
                }
                // 加载每个任务的子任务
                for (LearningActionCard card : cards) {
                    List<SubTask> subtasks = subTaskDao.getSubtasksByCardId(db, card.getId());
                    card.getSubtasks().addAll(subtasks);
                }
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(cards)));
            } catch (Exception exception) {
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("读取任务列表失败", exception)
                ));
            }
        });
    }

    @Override
    public void saveLearningCard(
            LearningActionCard card,
            AppCallback<SaveCardResult> callback
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> saveLearningCardInTransaction(card, callback));
    }

    private void saveLearningCardInTransaction(
            LearningActionCard card,
            AppCallback<SaveCardResult> callback
    ) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        long cardId;
        List<Reminder> savedReminders = new ArrayList<>();
        try {
            db = dbHelper.getWritableDatabase();
            db.beginTransaction();
            transactionStarted = true;

            cardId = taskDao.insertCard(db, card);
            insertSubTasks(db, cardId, card.getSubtasks());
            savedReminders = insertReminders(db, cardId, card.getReminders());

            db.setTransactionSuccessful();
        } catch (Exception exception) {
            appExecutors.mainThread(() -> callback.onResult(
                    AppResult.error("保存学习任务失败", exception)
            ));
            return;
        } finally {
            if (db != null && transactionStarted) {
                try {
                    db.endTransaction();
                } catch (Exception ignored) {
                    // Preserve the original transaction result.
                }
            }
        }

        if (savedReminders.isEmpty()) {
            SaveCardResult result = new SaveCardResult(cardId, false, false, null, "学习任务已保存");
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
            return;
        }

        final List<Reminder> remindersToSchedule = savedReminders;
        appExecutors.networkIO(() -> scheduleSavedReminders(cardId, remindersToSchedule, callback));
    }

    @Override
    public void deleteLearningCard(long cardId, AppCallback<DeleteCardResult> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> deleteLearningCardInTransaction(cardId, callback));
    }

    @Override
    public void startLearningCard(long cardId, AppCallback<DeleteCardResult> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> startLearningCardInTransaction(cardId, callback));
    }

    @Override
    public void completeLearningCard(long cardId, AppCallback<DeleteCardResult> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> completeLearningCardInTransaction(cardId, callback));
    }

    @Override
    public void cancelLearningCard(long cardId, AppCallback<DeleteCardResult> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> cancelLearningCardInTransaction(cardId, callback));
    }

    private void insertSubTasks(SQLiteDatabase db, long cardId, List<SubTask> subtasks) {
        for (int i = 0; i < subtasks.size(); i++) {
            SubTask source = subtasks.get(i);
            SubTask subTask = new SubTask(0L, cardId, source.getTitle(), TaskStatus.TODO, i);
            subTaskDao.insertSubTask(db, subTask);
        }
    }

    private List<Reminder> insertReminders(SQLiteDatabase db, long cardId, List<Reminder> reminders) {
        List<Reminder> savedReminders = new ArrayList<>();
        for (Reminder reminder : reminders) {
            reminder.setCardId(cardId);
            long reminderId = reminderDao.insertReminder(db, reminder);
            reminder.setId(reminderId);
            savedReminders.add(reminder);
        }
        return savedReminders;
    }

    private void scheduleSavedReminders(
            long cardId,
            List<Reminder> reminders,
            AppCallback<SaveCardResult> callback
    ) {
        reminderScheduler.checkAvailability(availabilityResult -> {
            AvailabilityResult availability = availabilityResult.getData();
            if (availabilityResult.getStatus() != AppResult.Status.SUCCESS
                    || availability == null
                    || availability.getStatus() != AvailabilityResult.Status.AVAILABLE) {
                SaveCardResult result = new SaveCardResult(
                        cardId,
                        false,
                        availability != null && availability.getStatus() == AvailabilityResult.Status.PERMISSION_DENIED,
                        availability == null ? null : availability.getPermissionToRequest(),
                        availability == null ? "学习任务已保存，提醒暂不可用" : availability.getMessage()
                );
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
                return;
            }
            appExecutors.networkIO(() -> scheduleReminderAtIndex(cardId, reminders, 0, true, callback));
        });
    }

    private void scheduleReminderAtIndex(
            long cardId,
            List<Reminder> reminders,
            int index,
            boolean allScheduled,
            AppCallback<SaveCardResult> callback
    ) {
        if (index >= reminders.size()) {
            SaveCardResult result = new SaveCardResult(
                    cardId,
                    allScheduled,
                    false,
                    null,
                    allScheduled ? "学习任务已保存，提醒已设置" : "学习任务已保存，部分提醒设置失败"
            );
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
            return;
        }

        Reminder reminder = reminders.get(index);
        reminderScheduler.scheduleReminder(reminder, scheduleResult -> {
            boolean scheduled = scheduleResult.getStatus() == AppResult.Status.SUCCESS
                    && scheduleResult.getData() != null
                    && scheduleResult.getData().isSuccess();
            ScheduleResult data = scheduleResult.getData();
            if (scheduled && data.getExternalEventId() != null) {
                appExecutors.diskIO(() -> {
                    try {
                        SQLiteDatabase db = dbHelper.getWritableDatabase();
                        reminderDao.updateExternalInfo(
                                db,
                                reminder.getId(),
                                data.getExternalEventId(),
                                data.getExternalSource()
                        );
                    } catch (Exception e) {
                        // The card is already saved; external id backfill can be retried later.
                        Log.e(AppConstants.TAG, "Failed to backfill externalEventId for reminder " + reminder.getId(), e);
                    }
                    appExecutors.networkIO(() -> scheduleReminderAtIndex(
                            cardId,
                            reminders,
                            index + 1,
                            allScheduled,
                            callback
                    ));
                });
                return;
            }
            appExecutors.networkIO(() -> scheduleReminderAtIndex(
                    cardId,
                    reminders,
                    index + 1,
                    allScheduled && scheduled,
                    callback
            ));
        });
    }

    private void startLearningCardInTransaction(long cardId, AppCallback<DeleteCardResult> callback) {
        try {
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            LearningActionCard card = taskDao.getCardById(db, cardId);
            if (card == null) {
                appExecutors.mainThread(() -> callback.onResult(AppResult.empty("任务不存在")));
                return;
            }

            long now = System.currentTimeMillis();
            String targetStatus = now >= card.getDeadline() ? TaskStatus.ENDED : TaskStatus.DOING;
            taskDao.updateStatus(db, cardId, targetStatus, now);
            String message = TaskStatus.ENDED.equals(targetStatus) ? "任务已到DDL，已结束" : "任务已开始";
            DeleteCardResult result = new DeleteCardResult(cardId, true, message);
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
        } catch (Exception exception) {
            appExecutors.mainThread(() -> callback.onResult(
                    AppResult.error("开始学习任务失败", exception)
            ));
        }
    }

    private void completeLearningCardInTransaction(long cardId, AppCallback<DeleteCardResult> callback) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        List<Reminder> reminders;
        try {
            db = dbHelper.getWritableDatabase();
            reminders = reminderDao.getRemindersByCardId(db, cardId);
            db.beginTransaction();
            transactionStarted = true;
            LearningActionCard card = taskDao.getCardById(db, cardId);
            if (card == null) {
                appExecutors.mainThread(() -> callback.onResult(AppResult.empty("TASK_NOT_FOUND")));
                return;
            }
            long now = System.currentTimeMillis();
            taskDao.updateStatus(db, cardId, TaskStatus.DONE, now);
            finishActiveFocusSession(db, cardId, now);
            db.setTransactionSuccessful();
        } catch (Exception exception) {
            appExecutors.mainThread(() -> callback.onResult(
                    AppResult.error("TASK_COMPLETE_FAILED", exception)
            ));
            return;
        } finally {
            if (db != null && transactionStarted) {
                try {
                    db.endTransaction();
                } catch (Exception ignored) {
                    // Preserve the original transaction result.
                }
            }
        }
        appExecutors.networkIO(() -> reminderScheduler.cancelReminders(reminders, result -> {
            boolean cancelled = result.getStatus() == AppResult.Status.SUCCESS && Boolean.TRUE.equals(result.getData());
            DeleteCardResult completeResult = new DeleteCardResult(cardId, cancelled, "TASK_COMPLETED");
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(completeResult)));
        }));
    }

    private void deleteLearningCardInTransaction(long cardId, AppCallback<DeleteCardResult> callback) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        List<Reminder> reminders;
        try {
            db = dbHelper.getWritableDatabase();
            reminders = reminderDao.getRemindersByCardId(db, cardId);
            db.beginTransaction();
            transactionStarted = true;
            subTaskDao.deleteSubTasksByCardId(db, cardId);
            reminderDao.deleteRemindersByCardId(db, cardId);
            focusSessionDao.deleteSessionsByCardId(db, cardId);
            taskDao.deleteCardById(db, cardId);
            db.setTransactionSuccessful();
        } catch (Exception exception) {
            appExecutors.mainThread(() -> callback.onResult(
                    AppResult.error("删除学习任务失败", exception)
            ));
            return;
        } finally {
            if (db != null && transactionStarted) {
                try {
                    db.endTransaction();
                } catch (Exception ignored) {
                    // Preserve the original transaction result.
                }
            }
        }
        appExecutors.networkIO(() -> reminderScheduler.cancelReminders(reminders, result -> {
            boolean cancelled = result.getStatus() == AppResult.Status.SUCCESS && Boolean.TRUE.equals(result.getData());
            String message = cancelled ? "任务已删除" : "任务已删除，但提醒取消失败";
            DeleteCardResult deleteResult = new DeleteCardResult(cardId, cancelled, message);
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(deleteResult)));
        }));
    }

    private void cancelLearningCardInTransaction(long cardId, AppCallback<DeleteCardResult> callback) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        List<Reminder> reminders;
        try {
            db = dbHelper.getWritableDatabase();
            reminders = reminderDao.getRemindersByCardId(db, cardId);
            db.beginTransaction();
            transactionStarted = true;
            long now = System.currentTimeMillis();
            taskDao.updateStatus(db, cardId, TaskStatus.CANCELED, now);
            finishActiveFocusSession(db, cardId, now);
            db.setTransactionSuccessful();
        } catch (Exception exception) {
            appExecutors.mainThread(() -> callback.onResult(
                    AppResult.error("取消学习任务失败", exception)
            ));
            return;
        } finally {
            if (db != null && transactionStarted) {
                try {
                    db.endTransaction();
                } catch (Exception ignored) {
                    // Preserve the original transaction result.
                }
            }
        }
        appExecutors.networkIO(() -> reminderScheduler.cancelReminders(reminders, result -> {
            boolean cancelled = result.getStatus() == AppResult.Status.SUCCESS && Boolean.TRUE.equals(result.getData());
            String message = cancelled ? "任务已取消" : "任务已取消，但提醒取消失败";
            DeleteCardResult cancelResult = new DeleteCardResult(cardId, cancelled, message);
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(cancelResult)));
        }));
    }

    @Override
    public void toggleSubtask(long subtaskId, String newStatus, AppCallback<Boolean> callback) {
        appExecutors.diskIO(() -> {
            try {
                SQLiteDatabase db = dbHelper.getWritableDatabase();
                subTaskDao.updateSubtaskStatus(db, subtaskId, newStatus);
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(true)));
            } catch (Exception exception) {
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("更新子任务失败", exception)
                ));
            }
        });
    }

    private void finishActiveFocusSession(
            SQLiteDatabase db,
            long cardId,
            long endTime
    ) {
        FocusSession activeSession = focusSessionDao.getActiveSessionByCardId(db, cardId);
        if (activeSession == null) {
            return;
        }
        long pausedDuration = focusDurationCalculator.calculatePausedDuration(activeSession, endTime);
        int actualMinutes = focusDurationCalculator.calculateActualMinutes(
                activeSession,
                endTime,
                pausedDuration
        );
        focusSessionDao.finishSession(
                db,
                activeSession.getId(),
                endTime,
                actualMinutes,
                FocusSessionStatus.CANCELED,
                pausedDuration
        );
        taskDao.updateLastProgressAt(db, cardId, endTime);
    }
}
