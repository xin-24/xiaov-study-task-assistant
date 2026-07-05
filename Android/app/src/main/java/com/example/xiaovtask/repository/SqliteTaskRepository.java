package com.example.xiaovtask.repository;

import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.FocusSessionStatus;
import com.example.xiaovtask.constant.ReminderStatus;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.constant.TaskOperationType;
import com.example.xiaovtask.data.local.DBHelper;
import com.example.xiaovtask.data.local.FocusSessionDao;
import com.example.xiaovtask.data.local.ReminderDao;
import com.example.xiaovtask.data.local.SubTaskDao;
import com.example.xiaovtask.data.local.StudyPlanBlockDao;
import com.example.xiaovtask.data.local.TaskDao;
import com.example.xiaovtask.data.local.TaskOperationDao;
import com.example.xiaovtask.model.AvailabilityResult;
import com.example.xiaovtask.model.DeleteCardResult;
import com.example.xiaovtask.model.FocusSession;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.PlanTaskResult;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.model.SaveCardResult;
import com.example.xiaovtask.model.ScheduleResult;
import com.example.xiaovtask.model.SubTask;
import com.example.xiaovtask.model.StudyDayPlan;
import com.example.xiaovtask.model.StudyPlanApplyResult;
import com.example.xiaovtask.model.StudyPlanItem;
import com.example.xiaovtask.model.StudyPlanBlock;
import com.example.xiaovtask.model.TaskExecutionPlan;
import com.example.xiaovtask.model.TaskFieldUpdate;
import com.example.xiaovtask.model.TaskOperationRecord;
import com.example.xiaovtask.model.UpdateTaskResult;
import com.example.xiaovtask.service.reminder.ReminderScheduler;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.FocusDurationCalculator;
import com.example.xiaovtask.util.LearningCardValidator;
import com.example.xiaovtask.util.TaskMutationPolicy;
import com.example.xiaovtask.util.StudyPlanValidator;
import com.example.xiaovtask.util.TaskFieldUpdatePolicy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class SqliteTaskRepository implements TaskRepository {
    private final DBHelper dbHelper;
    private final TaskDao taskDao;
    private final SubTaskDao subTaskDao;
    private final ReminderDao reminderDao;
    private final FocusSessionDao focusSessionDao;
    private final TaskOperationDao taskOperationDao;
    private final StudyPlanBlockDao studyPlanBlockDao;
    private final ReminderScheduler reminderScheduler;
    private final AppExecutors appExecutors;
    private final FocusDurationCalculator focusDurationCalculator;

    public SqliteTaskRepository(
            DBHelper dbHelper,
            TaskDao taskDao,
            SubTaskDao subTaskDao,
            ReminderDao reminderDao,
            FocusSessionDao focusSessionDao,
            TaskOperationDao taskOperationDao,
            StudyPlanBlockDao studyPlanBlockDao,
            ReminderScheduler reminderScheduler,
            AppExecutors appExecutors,
            FocusDurationCalculator focusDurationCalculator
    ) {
        this.dbHelper = dbHelper;
        this.taskDao = taskDao;
        this.subTaskDao = subTaskDao;
        this.reminderDao = reminderDao;
        this.focusSessionDao = focusSessionDao;
        this.taskOperationDao = taskOperationDao;
        this.studyPlanBlockDao = studyPlanBlockDao;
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
        saveLearningCard(card, null, callback);
    }

    @Override
    public void saveLearningCard(
            LearningActionCard card,
            String operationId,
            AppCallback<SaveCardResult> callback
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> saveLearningCardInTransaction(card, operationId, callback));
    }

    private void saveLearningCardInTransaction(
            LearningActionCard card,
            String operationId,
            AppCallback<SaveCardResult> callback
    ) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        long cardId;
        List<Reminder> savedReminders = new ArrayList<>();
        try {
            db = dbHelper.getWritableDatabase();
            TaskOperationRecord replay = findReplay(db, operationId, TaskOperationType.CREATE);
            if (replay != null) {
                SaveCardResult result = new SaveCardResult(
                        replay.getTargetId(), false, false, null, "任务已经创建"
                );
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
                return;
            }
            if (!LearningCardValidator.isValidForCreate(card, System.currentTimeMillis())) {
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error(AppConstants.ERROR_TASK_CREATE_INVALID, null)
                ));
                return;
            }
            db.beginTransaction();
            transactionStarted = true;

            cardId = taskDao.insertCard(db, card);
            insertSubTasks(db, cardId, card.getSubtasks());
            savedReminders = insertReminders(db, cardId, card.getReminders());
            taskOperationDao.insertSuccess(
                    db, operationId, TaskOperationType.CREATE, cardId,
                    savedReminders.size(), "TASK_CREATED", System.currentTimeMillis()
            );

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
        deleteLearningCard(cardId, 0L, callback);
    }

    @Override
    public void deleteLearningCard(
            long cardId,
            long expectedUpdatedAt,
            AppCallback<DeleteCardResult> callback
    ) {
        deleteLearningCard(cardId, expectedUpdatedAt, null, callback);
    }

    @Override
    public void deleteLearningCard(
            long cardId,
            long expectedUpdatedAt,
            String operationId,
            AppCallback<DeleteCardResult> callback
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> deleteLearningCardInTransaction(
                cardId, expectedUpdatedAt, operationId, callback
        ));
    }

    @Override
    public void startLearningCard(long cardId, AppCallback<DeleteCardResult> callback) {
        startLearningCard(cardId, 0L, callback);
    }

    @Override
    public void startLearningCard(
            long cardId,
            long expectedUpdatedAt,
            AppCallback<DeleteCardResult> callback
    ) {
        startLearningCard(cardId, expectedUpdatedAt, null, callback);
    }

    @Override
    public void startLearningCard(
            long cardId,
            long expectedUpdatedAt,
            String operationId,
            AppCallback<DeleteCardResult> callback
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> startLearningCardInTransaction(
                cardId, expectedUpdatedAt, operationId, callback
        ));
    }

    @Override
    public void completeLearningCard(long cardId, AppCallback<DeleteCardResult> callback) {
        completeLearningCard(cardId, 0L, callback);
    }

    @Override
    public void completeLearningCard(
            long cardId,
            long expectedUpdatedAt,
            AppCallback<DeleteCardResult> callback
    ) {
        completeLearningCard(cardId, expectedUpdatedAt, null, callback);
    }

    @Override
    public void completeLearningCard(
            long cardId,
            long expectedUpdatedAt,
            String operationId,
            AppCallback<DeleteCardResult> callback
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> completeLearningCardInTransaction(
                cardId, expectedUpdatedAt, operationId, callback
        ));
    }

    @Override
    public void cancelLearningCard(long cardId, AppCallback<DeleteCardResult> callback) {
        cancelLearningCard(cardId, 0L, callback);
    }

    @Override
    public void cancelLearningCard(
            long cardId,
            long expectedUpdatedAt,
            AppCallback<DeleteCardResult> callback
    ) {
        cancelLearningCard(cardId, expectedUpdatedAt, null, callback);
    }

    @Override
    public void cancelLearningCard(
            long cardId,
            long expectedUpdatedAt,
            String operationId,
            AppCallback<DeleteCardResult> callback
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> cancelLearningCardInTransaction(
                cardId, expectedUpdatedAt, operationId, callback
        ));
    }

    @Override
    public void planTaskExecution(
            long cardId,
            TaskExecutionPlan plan,
            AppCallback<PlanTaskResult> callback
    ) {
        planTaskExecution(cardId, plan, null, callback);
    }

    @Override
    public void planTaskExecution(
            long cardId,
            TaskExecutionPlan plan,
            String operationId,
            AppCallback<PlanTaskResult> callback
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> persistExecutionPlan(cardId, plan, operationId, callback));
    }

    @Override
    public void applyStudyDayPlan(
            StudyDayPlan plan,
            AppCallback<StudyPlanApplyResult> callback
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> persistStudyDayPlan(plan, callback));
    }

    @Override
    public void updateTaskField(
            long cardId,
            TaskFieldUpdate update,
            String operationId,
            AppCallback<UpdateTaskResult> callback
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> persistTaskFieldUpdate(
                cardId, update, operationId, callback
        ));
    }

    private void persistTaskFieldUpdate(
            long cardId,
            TaskFieldUpdate update,
            String operationId,
            AppCallback<UpdateTaskResult> callback
    ) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        List<Reminder> previousReminders = new ArrayList<>();
        List<Reminder> updatedReminders = new ArrayList<>();
        try {
            db = dbHelper.getWritableDatabase();
            TaskOperationRecord replay = findReplay(
                    db, operationId, TaskOperationType.UPDATE_FIELD
            );
            if (replay != null) {
                deliverUpdateSuccess(callback, basicUpdateResult(replay.getTargetId()));
                return;
            }
            LearningActionCard card = taskDao.getCardById(db, cardId);
            String validationError = validateTaskFieldUpdate(db, card, update);
            if (validationError != null) {
                deliverUpdateFailure(callback, validationError, null);
                return;
            }
            if (TaskFieldUpdate.FIELD_DEADLINE.equals(update.getField())) {
                previousReminders = reminderDao.getPendingDeadlineReminders(db, cardId);
            }
            db.beginTransaction();
            transactionStarted = true;
            applyTaskFieldUpdate(
                    db, card, update, previousReminders, updatedReminders
            );
            taskOperationDao.insertSuccess(
                    db, operationId, TaskOperationType.UPDATE_FIELD, cardId,
                    1, UpdateTaskResult.MESSAGE_SUCCESS, System.currentTimeMillis()
            );
            db.setTransactionSuccessful();
        } catch (Exception exception) {
            Log.e(AppConstants.TAG, "Failed to update task field", exception);
            deliverUpdateFailure(callback, UpdateTaskResult.ERROR_FAILED, exception);
            return;
        } finally {
            endTransactionSafely(db, transactionStarted, "update task field");
        }
        if (!TaskFieldUpdate.FIELD_DEADLINE.equals(update.getField())) {
            deliverUpdateSuccess(callback, basicUpdateResult(cardId));
            return;
        }
        List<Reminder> oldItems = previousReminders;
        List<Reminder> newItems = updatedReminders;
        appExecutors.networkIO(() -> replaceUpdatedDeadlineReminders(
                cardId, oldItems, newItems, callback
        ));
    }

    private String validateTaskFieldUpdate(
            SQLiteDatabase db,
            LearningActionCard card,
            TaskFieldUpdate update
    ) {
        if (card == null) {
            return UpdateTaskResult.ERROR_TASK_NOT_FOUND;
        }
        if (update == null || hasVersionChanged(card, update.getExpectedUpdatedAt())) {
            return update == null
                    ? UpdateTaskResult.ERROR_INVALID
                    : UpdateTaskResult.ERROR_STATE_CHANGED;
        }
        if (!TaskStatus.TODO.equals(card.getStatus()) && !TaskStatus.DOING.equals(card.getStatus())) {
            return UpdateTaskResult.ERROR_INVALID;
        }
        String field = update.getField();
        if (TaskFieldUpdate.FIELD_TITLE.equals(field)) {
            return isLengthBetween(update.getValue(), 1, 50) ? null : UpdateTaskResult.ERROR_INVALID;
        }
        if (TaskFieldUpdate.FIELD_COURSE.equals(field)) {
            return update.getValue() != null && update.getValue().length() <= 30
                    ? null : UpdateTaskResult.ERROR_INVALID;
        }
        if (TaskFieldUpdate.FIELD_DEADLINE.equals(field)) {
            return isValidDeadlineUpdate(db, card, update.getDeadline())
                    ? null : UpdateTaskResult.ERROR_INVALID;
        }
        if (TaskFieldUpdate.FIELD_ESTIMATED_DURATION.equals(field)) {
            return isValidDurationUpdate(db, card, update.getEstimatedDurationMinutes())
                    ? null : UpdateTaskResult.ERROR_INVALID;
        }
        return UpdateTaskResult.ERROR_INVALID;
    }

    private boolean isLengthBetween(String value, int min, int max) {
        return value != null && value.trim().length() >= min && value.trim().length() <= max;
    }

    private boolean isValidDeadlineUpdate(
            SQLiteDatabase db,
            LearningActionCard card,
            long deadline
    ) {
        long now = System.currentTimeMillis();
        if (deadline <= now || card.getPlannedEndTime() != null
                && card.getPlannedEndTime() > deadline) {
            return false;
        }
        for (StudyPlanBlock block : studyPlanBlockDao.getFutureBlocksByCardId(
                db, card.getId(), now
        )) {
            if (block.getPlannedEnd() > deadline) {
                return false;
            }
        }
        return true;
    }

    private boolean isValidDurationUpdate(
            SQLiteDatabase db,
            LearningActionCard card,
            int durationMinutes
    ) {
        int committedMinutes = focusSessionDao.sumActualMinutesByCardId(db, card.getId());
        for (StudyPlanBlock block : studyPlanBlockDao.getFutureBlocksByCardId(
                db, card.getId(), System.currentTimeMillis()
        )) {
            committedMinutes += block.getPlannedMinutes();
        }
        return TaskFieldUpdatePolicy.isDurationValid(durationMinutes, committedMinutes);
    }

    private void applyTaskFieldUpdate(
            SQLiteDatabase db,
            LearningActionCard card,
            TaskFieldUpdate update,
            List<Reminder> previousReminders,
            List<Reminder> updatedReminders
    ) {
        long now = System.currentTimeMillis();
        int updatedRows;
        switch (update.getField()) {
            case TaskFieldUpdate.FIELD_TITLE:
                updatedRows = taskDao.updateTitle(
                        db, card.getId(), update.getValue().trim(), now
                );
                reminderDao.updateTitleByCardId(db, card.getId(), update.getValue().trim());
                break;
            case TaskFieldUpdate.FIELD_COURSE:
                updatedRows = taskDao.updateCourse(db, card.getId(), update.getValue().trim(), now);
                break;
            case TaskFieldUpdate.FIELD_DEADLINE:
                updatedRows = applyDeadlineUpdate(
                        db, card, update.getDeadline(), now,
                        previousReminders, updatedReminders
                );
                break;
            case TaskFieldUpdate.FIELD_ESTIMATED_DURATION:
                updatedRows = applyDurationUpdate(
                        db, card, update.getEstimatedDurationMinutes(), now
                );
                break;
            default:
                throw new IllegalArgumentException("Unsupported task field");
        }
        if (updatedRows != 1) {
            throw new IllegalStateException("Task field update affected " + updatedRows + " rows");
        }
    }

    private int applyDeadlineUpdate(
            SQLiteDatabase db,
            LearningActionCard card,
            long deadline,
            long now,
            List<Reminder> previousReminders,
            List<Reminder> updatedReminders
    ) {
        int estimated = card.getEstimatedDurationMinutes() == null
                ? 0 : card.getEstimatedDurationMinutes();
        int actual = focusSessionDao.sumActualMinutesByCardId(db, card.getId());
        long latestStart = TaskFieldUpdatePolicy.calculateLatestStart(
                deadline, estimated, actual, now
        );
        int updated = taskDao.updateDeadline(db, card.getId(), deadline, latestStart, now);
        shiftDeadlineReminders(
                db, card, deadline, now, previousReminders, updatedReminders
        );
        return updated;
    }

    private int applyDurationUpdate(
            SQLiteDatabase db,
            LearningActionCard card,
            int durationMinutes,
            long now
    ) {
        int actual = focusSessionDao.sumActualMinutesByCardId(db, card.getId());
        long latestStart = TaskFieldUpdatePolicy.calculateLatestStart(
                card.getDeadline(), durationMinutes, actual, now
        );
        return taskDao.updateEstimatedDuration(
                db, card.getId(), durationMinutes, latestStart, now
        );
    }

    private void shiftDeadlineReminders(
            SQLiteDatabase db,
            LearningActionCard card,
            long newDeadline,
            long now,
            List<Reminder> previousReminders,
            List<Reminder> updatedReminders
    ) {
        for (Reminder reminder : previousReminders) {
            long newRemindTime = TaskFieldUpdatePolicy.shiftReminderTime(
                    card.getDeadline(), reminder.getRemindTime(), newDeadline
            );
            if (newRemindTime <= now) {
                reminderDao.deleteReminderById(db, reminder.getId());
            } else {
                reminderDao.updateReminderTime(db, reminder.getId(), newRemindTime);
                reminder.setRemindTime(newRemindTime);
                reminder.setExternalEventId(null);
                reminder.setExternalSource(null);
                updatedReminders.add(reminder);
            }
        }
    }

    private UpdateTaskResult basicUpdateResult(long cardId) {
        return new UpdateTaskResult(
                cardId, true, false, null, UpdateTaskResult.MESSAGE_SUCCESS
        );
    }

    private void replaceUpdatedDeadlineReminders(
            long cardId,
            List<Reminder> previousReminders,
            List<Reminder> updatedReminders,
            AppCallback<UpdateTaskResult> callback
    ) {
        if (previousReminders.isEmpty()) {
            checkUpdatedReminderAvailability(
                    cardId, updatedReminders, true, callback
            );
            return;
        }
        reminderScheduler.cancelReminders(previousReminders, cancelResult -> {
            boolean cancelled = cancelResult.getStatus() == AppResult.Status.SUCCESS
                    && Boolean.TRUE.equals(cancelResult.getData());
            appExecutors.networkIO(() -> checkUpdatedReminderAvailability(
                    cardId, updatedReminders, cancelled, callback
            ));
        });
    }

    private void checkUpdatedReminderAvailability(
            long cardId,
            List<Reminder> reminders,
            boolean previousCancelled,
            AppCallback<UpdateTaskResult> callback
    ) {
        if (reminders.isEmpty()) {
            deliverUpdatedReminderResult(
                    cardId, 0, 0, previousCancelled, false, null, callback
            );
            return;
        }
        reminderScheduler.checkAvailability(availabilityResult -> {
            AvailabilityResult availability = availabilityResult.getData();
            boolean available = availabilityResult.getStatus() == AppResult.Status.SUCCESS
                    && availability != null
                    && availability.getStatus() == AvailabilityResult.Status.AVAILABLE;
            if (!available) {
                boolean needPermission = availability != null
                        && availability.getStatus() == AvailabilityResult.Status.PERMISSION_DENIED;
                deliverUpdateSuccess(callback, new UpdateTaskResult(
                        cardId, false, needPermission,
                        availability == null ? null : availability.getPermissionToRequest(),
                        UpdateTaskResult.MESSAGE_REMINDER_UNAVAILABLE
                ));
                return;
            }
            appExecutors.networkIO(() -> scheduleUpdatedReminder(
                    cardId, reminders, 0, 0, previousCancelled, callback
            ));
        });
    }

    private void scheduleUpdatedReminder(
            long cardId,
            List<Reminder> reminders,
            int index,
            int scheduledCount,
            boolean previousCancelled,
            AppCallback<UpdateTaskResult> callback
    ) {
        if (index >= reminders.size()) {
            deliverUpdatedReminderResult(
                    cardId, reminders.size(), scheduledCount, previousCancelled,
                    false, null, callback
            );
            return;
        }
        Reminder reminder = reminders.get(index);
        reminderScheduler.scheduleReminder(reminder, scheduleResult -> {
            ScheduleResult external = scheduleResult.getData();
            boolean scheduled = scheduleResult.getStatus() == AppResult.Status.SUCCESS
                    && external != null && external.isSuccess();
            int nextCount = scheduled ? scheduledCount + 1 : scheduledCount;
            if (scheduled && external.getExternalEventId() != null) {
                appExecutors.diskIO(() -> backfillStudyPlanReminder(reminder, external, () ->
                        appExecutors.networkIO(() -> scheduleUpdatedReminder(
                                cardId, reminders, index + 1, nextCount,
                                previousCancelled, callback
                        ))
                ));
                return;
            }
            appExecutors.networkIO(() -> scheduleUpdatedReminder(
                    cardId, reminders, index + 1, nextCount,
                    previousCancelled, callback
            ));
        });
    }

    private void deliverUpdatedReminderResult(
            long cardId,
            int reminderCount,
            int scheduledCount,
            boolean previousCancelled,
            boolean needPermission,
            String permissionToRequest,
            AppCallback<UpdateTaskResult> callback
    ) {
        String message = scheduledCount < reminderCount
                ? UpdateTaskResult.MESSAGE_REMINDER_PARTIAL
                : previousCancelled
                ? UpdateTaskResult.MESSAGE_SUCCESS
                : UpdateTaskResult.MESSAGE_CANCEL_WARNING;
        deliverUpdateSuccess(callback, new UpdateTaskResult(
                cardId,
                scheduledCount == reminderCount && previousCancelled,
                needPermission,
                permissionToRequest,
                message
        ));
    }

    private void deliverUpdateSuccess(
            AppCallback<UpdateTaskResult> callback,
            UpdateTaskResult result
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
    }

    private void deliverUpdateFailure(
            AppCallback<UpdateTaskResult> callback,
            String message,
            Exception exception
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(message, exception)));
    }

    private void persistStudyDayPlan(
            StudyDayPlan plan,
            AppCallback<StudyPlanApplyResult> callback
    ) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        List<Reminder> previousReminders = new ArrayList<>();
        List<Reminder> newReminders = new ArrayList<>();
        try {
            db = dbHelper.getWritableDatabase();
            String operationType = "replan_study_day".equals(plan.getActionType())
                    ? TaskOperationType.REPLAN_STUDY_DAY
                    : TaskOperationType.PLAN_STUDY_DAY;
            TaskOperationRecord replay = findReplay(db, plan.getOperationId(), operationType);
            if (replay != null) {
                StudyPlanApplyResult result = new StudyPlanApplyResult(
                        replay.getResultValue(), 0, true, false, null,
                        StudyPlanApplyResult.MESSAGE_SUCCESS
                );
                deliverStudyPlanSuccess(callback, result);
                return;
            }
            List<LearningActionCard> cards = taskDao.queryAllCards(db);
            String validationError = validateStudyDayPlan(db, cards, plan);
            if (validationError != null) {
                deliverStudyPlanError(callback, validationError, null);
                return;
            }
            previousReminders = collectPreviousPlanReminders(db, plan);
            db.beginTransaction();
            transactionStarted = true;
            newReminders = writeStudyPlan(db, cards, plan);
            taskOperationDao.insertSuccess(
                    db, plan.getOperationId(), operationType, 0L,
                    countPlannedTasks(plan), StudyPlanApplyResult.MESSAGE_SUCCESS,
                    System.currentTimeMillis()
            );
            db.setTransactionSuccessful();
        } catch (Exception exception) {
            Log.e(AppConstants.TAG, "Failed to apply study day plan", exception);
            deliverStudyPlanError(callback, StudyPlanApplyResult.ERROR_APPLY_FAILED, exception);
            return;
        } finally {
            endTransactionSafely(db, transactionStarted, "study day plan");
        }
        List<Reminder> oldItems = previousReminders;
        List<Reminder> newItems = newReminders;
        appExecutors.networkIO(() -> replaceStudyPlanReminders(
                countPlannedTasks(plan), oldItems, newItems, callback
        ));
    }

    private String validateStudyDayPlan(
            SQLiteDatabase db,
            List<LearningActionCard> cards,
            StudyDayPlan plan
    ) {
        if (plan == null || plan.getItems().isEmpty() || plan.getItems().size() > 12) {
            return StudyPlanApplyResult.ERROR_INVALID;
        }
        Map<Long, LearningActionCard> cardsById = new HashMap<>();
        for (LearningActionCard card : cards) {
            cardsById.put(card.getId(), card);
        }
        Set<Long> plannedIds = new HashSet<>();
        long now = System.currentTimeMillis();
        for (StudyPlanItem item : plan.getItems()) {
            LearningActionCard card = cardsById.get(item.getTaskId());
            if (card == null || !isActiveTask(card)) {
                return StudyPlanApplyResult.ERROR_TASK_UNAVAILABLE;
            }
            plannedIds.add(item.getTaskId());
            if (hasVersionChanged(card, item.getExpectedUpdatedAt())) {
                return StudyPlanApplyResult.ERROR_STATE_CHANGED;
            }
            if (!isValidStudyPlanItem(item, card, now)) {
                return StudyPlanApplyResult.ERROR_INVALID;
            }
        }
        if (!fitsRemainingWorkload(db, cardsById, plan.getItems())
                || StudyPlanValidator.hasOverlap(plan.getItems())
                || conflictsWithUnchangedCards(db, cards, plan.getItems(), plannedIds, now)) {
            return StudyPlanApplyResult.ERROR_CONFLICT;
        }
        return null;
    }

    private boolean isValidStudyPlanItem(
            StudyPlanItem item,
            LearningActionCard card,
            long now
    ) {
        return item.getSubtasks() != null
                && !item.getSubtasks().isEmpty()
                && item.getSubtasks().size() <= 6
                && item.getFocusMinutes() >= 5
                && item.getFocusMinutes() <= 180
                && item.getReminderBeforeMinutes() >= 0
                && item.getReminderBeforeMinutes() <= 1440
                && item.getPlannedStart() > now
                && item.getReminderTime() > now
                && item.getPlannedEnd() <= card.getDeadline();
    }

    private boolean conflictsWithUnchangedCards(
            SQLiteDatabase db,
            List<LearningActionCard> cards,
            List<StudyPlanItem> items,
            Set<Long> plannedIds,
            long now
    ) {
        Set<Long> cardsWithBlocks = new HashSet<>();
        for (StudyPlanBlock block : studyPlanBlockDao.getAllFutureBlocks(db, now)) {
            cardsWithBlocks.add(block.getCardId());
            if (plannedIds.contains(block.getCardId())) {
                continue;
            }
            if (overlapsAny(items, block.getPlannedStart(), block.getPlannedEnd())) {
                return true;
            }
        }
        for (LearningActionCard card : cards) {
            if (plannedIds.contains(card.getId()) || !isActiveTask(card)
                    || cardsWithBlocks.contains(card.getId())
                    || card.getPlannedStartTime() == null || card.getPlannedEndTime() == null) {
                continue;
            }
            if (overlapsAny(items, card.getPlannedStartTime(), card.getPlannedEndTime())) {
                return true;
            }
        }
        return false;
    }

    private boolean overlapsAny(List<StudyPlanItem> items, long start, long end) {
        for (StudyPlanItem item : items) {
            if (overlaps(item.getPlannedStart(), item.getPlannedEnd(), start, end)) {
                return true;
            }
        }
        return false;
    }

    private boolean fitsRemainingWorkload(
            SQLiteDatabase db,
            Map<Long, LearningActionCard> cardsById,
            List<StudyPlanItem> items
    ) {
        Map<Long, Integer> remainingByTask = new HashMap<>();
        for (Map.Entry<Long, LearningActionCard> entry : cardsById.entrySet()) {
            LearningActionCard card = entry.getValue();
            Integer estimated = card.getEstimatedDurationMinutes();
            if (estimated == null) {
                continue;
            }
            int actual = focusSessionDao.sumActualMinutesByCardId(
                    db, card.getId()
            );
            FocusSession activeSession = focusSessionDao.getActiveSessionByCardId(
                    db, card.getId()
            );
            if (activeSession != null) {
                long now = System.currentTimeMillis();
                long pausedDuration = focusDurationCalculator.calculatePausedDuration(
                        activeSession, now
                );
                actual += focusDurationCalculator.calculateActualMinutes(
                        activeSession, now, pausedDuration
                );
            }
            remainingByTask.put(entry.getKey(), Math.max(estimated - actual, 0));
        }
        return StudyPlanValidator.fitsRemainingWorkload(items, remainingByTask);
    }

    private boolean overlaps(long firstStart, long firstEnd, long secondStart, long secondEnd) {
        return Math.max(firstStart, secondStart) < Math.min(firstEnd, secondEnd);
    }

    private boolean isActiveTask(LearningActionCard card) {
        return TaskStatus.TODO.equals(card.getStatus()) || TaskStatus.DOING.equals(card.getStatus());
    }

    private List<Reminder> collectPreviousPlanReminders(
            SQLiteDatabase db,
            StudyDayPlan plan
    ) {
        List<Reminder> reminders = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        for (StudyPlanItem item : plan.getItems()) {
            if (visited.add(item.getTaskId())) {
                reminders.addAll(reminderDao.getPlanStartReminders(db, item.getTaskId()));
            }
        }
        return reminders;
    }

    private List<Reminder> writeStudyPlan(
            SQLiteDatabase db,
            List<LearningActionCard> cards,
            StudyDayPlan plan
    ) {
        Map<Long, LearningActionCard> cardsById = new HashMap<>();
        for (LearningActionCard card : cards) {
            cardsById.put(card.getId(), card);
        }
        List<Reminder> reminders = new ArrayList<>();
        Set<Long> initializedCards = new HashSet<>();
        long now = System.currentTimeMillis();
        int sortOrder = 0;
        for (StudyPlanItem item : plan.getItems()) {
            LearningActionCard card = cardsById.get(item.getTaskId());
            TaskExecutionPlan executionPlan = new TaskExecutionPlan(
                    item.getSubtasks(), item.getPlannedStart(),
                    item.getFocusMinutes(), item.getReminderBeforeMinutes()
            );
            if (initializedCards.add(card.getId())) {
                updatePlanWindow(db, card, executionPlan);
                replacePendingSubtasks(db, card.getId(), collectSubtasks(plan, card.getId()));
                reminderDao.deletePlanStartReminders(db, card.getId());
                studyPlanBlockDao.deleteFutureBlocksByCardId(db, card.getId(), now);
            }
            StudyPlanBlock block = new StudyPlanBlock(
                    0L, card.getId(), item.getPlannedStart(), item.getPlannedEnd(),
                    item.getFocusMinutes(), StudyPlanBlock.STATUS_PLANNED,
                    sortOrder++, plan.getOperationId()
            );
            block.setId(studyPlanBlockDao.insertBlock(db, block, now));
            reminders.add(insertPlanStartReminder(db, card, executionPlan));
        }
        return reminders;
    }

    private List<String> collectSubtasks(StudyDayPlan plan, long cardId) {
        List<String> result = new ArrayList<>();
        for (StudyPlanItem item : plan.getItems()) {
            if (item.getTaskId() != cardId) {
                continue;
            }
            for (String title : item.getSubtasks()) {
                if (title != null && !title.trim().isEmpty() && !result.contains(title.trim())) {
                    result.add(title.trim());
                }
            }
        }
        return result;
    }

    private int countPlannedTasks(StudyDayPlan plan) {
        Set<Long> taskIds = new HashSet<>();
        for (StudyPlanItem item : plan.getItems()) {
            taskIds.add(item.getTaskId());
        }
        return taskIds.size();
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

    private void persistExecutionPlan(
            long cardId,
            TaskExecutionPlan plan,
            String operationId,
            AppCallback<PlanTaskResult> callback
    ) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        List<Reminder> previousReminders = new ArrayList<>();
        Reminder newReminder = null;
        try {
            db = dbHelper.getWritableDatabase();
            TaskOperationRecord replay = findReplay(
                    db, operationId, TaskOperationType.PLAN_EXECUTION
            );
            if (replay != null) {
                deliverPlanSuccess(callback, new PlanTaskResult(
                        replay.getTargetId(), false, true, false, null,
                        PlanTaskResult.MESSAGE_SUCCESS
                ));
                return;
            }
            LearningActionCard card = taskDao.getCardById(db, cardId);
            if (card == null) {
                deliverPlanEmpty(callback, PlanTaskResult.ERROR_TASK_NOT_FOUND);
                return;
            }
            String validationError = validateExecutionPlan(db, card, plan);
            if (validationError != null) {
                deliverPlanError(callback, validationError, null);
                return;
            }
            previousReminders = reminderDao.getPlanStartReminders(db, cardId);
            db.beginTransaction();
            transactionStarted = true;
            long now = System.currentTimeMillis();
            updatePlanWindow(db, card, plan);
            replacePendingSubtasks(db, cardId, plan.getSubtasks());
            reminderDao.deletePlanStartReminders(db, cardId);
            studyPlanBlockDao.deleteFutureBlocksByCardId(db, cardId, now);
            StudyPlanBlock block = new StudyPlanBlock(
                    0L, cardId, plan.getPlannedStartTime(), plan.getPlannedEndTime(),
                    plan.getFocusMinutes(), StudyPlanBlock.STATUS_PLANNED, 0, operationId
            );
            block.setId(studyPlanBlockDao.insertBlock(db, block, now));
            newReminder = insertPlanStartReminder(db, card, plan);
            taskOperationDao.insertSuccess(
                    db, operationId, TaskOperationType.PLAN_EXECUTION, cardId,
                    1, PlanTaskResult.MESSAGE_SUCCESS, System.currentTimeMillis()
            );
            db.setTransactionSuccessful();
        } catch (Exception exception) {
            Log.e(AppConstants.TAG, "Failed to apply task execution plan: " + cardId, exception);
            deliverPlanError(callback, PlanTaskResult.ERROR_APPLY_FAILED, exception);
            return;
        } finally {
            endTransactionSafely(db, transactionStarted, "execution plan");
        }
        List<Reminder> remindersToCancel = previousReminders;
        Reminder reminderToSchedule = newReminder;
        appExecutors.networkIO(() -> replacePlanReminder(
                cardId,
                remindersToCancel,
                reminderToSchedule,
                callback
        ));
    }

    private String validateExecutionPlan(
            SQLiteDatabase db,
            LearningActionCard card,
            TaskExecutionPlan plan
    ) {
        if (hasVersionChanged(card, plan.getExpectedUpdatedAt())) {
            return PlanTaskResult.ERROR_STATE_CHANGED;
        }
        if (!TaskStatus.TODO.equals(card.getStatus()) && !TaskStatus.DOING.equals(card.getStatus())) {
            return PlanTaskResult.ERROR_TASK_INACTIVE;
        }
        long now = System.currentTimeMillis();
        if (plan.getSubtasks().isEmpty()
                || plan.getSubtasks().size() > 6
                || plan.getFocusMinutes() < 5
                || plan.getFocusMinutes() > 180
                || plan.getReminderBeforeMinutes() < 0
                || plan.getReminderBeforeMinutes() > 1440
                || plan.getPlannedStartTime() <= now
                || plan.getReminderTime() <= now
                || plan.getPlannedEndTime() > card.getDeadline()) {
            return PlanTaskResult.ERROR_TIME_INVALID;
        }
        Integer estimated = card.getEstimatedDurationMinutes();
        int actual = focusSessionDao.sumActualMinutesByCardId(db, card.getId());
        if (estimated != null && plan.getFocusMinutes() > Math.max(estimated - actual, 0)) {
            return PlanTaskResult.ERROR_TIME_INVALID;
        }
        String conflictTitle = findPlanConflict(db, card.getId(), plan);
        return conflictTitle == null
                ? null
                : PlanTaskResult.ERROR_TIME_CONFLICT + ":" + conflictTitle;
    }

    private String findPlanConflict(
            SQLiteDatabase db,
            long targetCardId,
            TaskExecutionPlan plan
    ) {
        List<LearningActionCard> cards = taskDao.queryAllCards(db);
        Map<Long, LearningActionCard> cardsById = new HashMap<>();
        for (LearningActionCard card : cards) {
            cardsById.put(card.getId(), card);
        }
        Set<Long> cardsWithBlocks = new HashSet<>();
        for (StudyPlanBlock block : studyPlanBlockDao.getAllFutureBlocks(
                db, System.currentTimeMillis()
        )) {
            cardsWithBlocks.add(block.getCardId());
            if (block.getCardId() == targetCardId || !overlaps(
                    plan.getPlannedStartTime(), plan.getPlannedEndTime(),
                    block.getPlannedStart(), block.getPlannedEnd()
            )) {
                continue;
            }
            LearningActionCard card = cardsById.get(block.getCardId());
            return card == null ? "已有学习计划" : card.getTitle();
        }
        for (LearningActionCard existing : cards) {
            if (existing.getId() == targetCardId
                    || cardsWithBlocks.contains(existing.getId())
                    || existing.getPlannedStartTime() == null
                    || existing.getPlannedEndTime() == null
                    || (!TaskStatus.TODO.equals(existing.getStatus())
                    && !TaskStatus.DOING.equals(existing.getStatus()))) {
                continue;
            }
            long overlapStart = Math.max(plan.getPlannedStartTime(), existing.getPlannedStartTime());
            long overlapEnd = Math.min(plan.getPlannedEndTime(), existing.getPlannedEndTime());
            if (overlapStart < overlapEnd) {
                return existing.getTitle();
            }
        }
        return null;
    }

    private void updatePlanWindow(
            SQLiteDatabase db,
            LearningActionCard card,
            TaskExecutionPlan plan
    ) {
        long now = System.currentTimeMillis();
        int remainingMinutes = card.getEstimatedDurationMinutes() == null
                ? plan.getFocusMinutes()
                : card.getEstimatedDurationMinutes();
        long latestStart = Math.max(
                now,
                card.getDeadline() - remainingMinutes * 60L * 1000L
        );
        int updated = taskDao.updatePlanWindow(
                db,
                card.getId(),
                plan.getPlannedStartTime(),
                plan.getPlannedEndTime(),
                latestStart,
                now
        );
        if (updated != 1) {
            throw new IllegalStateException("Plan window update affected " + updated + " rows");
        }
    }

    private void replacePendingSubtasks(
            SQLiteDatabase db,
            long cardId,
            List<String> plannedSubtasks
    ) {
        List<SubTask> existing = subTaskDao.getSubtasksByCardId(db, cardId);
        int nextSortOrder = 0;
        List<String> completedTitles = new ArrayList<>();
        for (SubTask subTask : existing) {
            if (TaskStatus.DONE.equals(subTask.getStatus())) {
                completedTitles.add(subTask.getTitle());
                nextSortOrder = Math.max(nextSortOrder, subTask.getSortOrder() + 1);
            }
        }
        subTaskDao.deletePendingSubTasksByCardId(db, cardId);
        for (String title : plannedSubtasks) {
            String normalizedTitle = title == null ? "" : title.trim();
            if (normalizedTitle.isEmpty() || completedTitles.contains(normalizedTitle)) {
                continue;
            }
            subTaskDao.insertSubTask(db, new SubTask(
                    0L,
                    cardId,
                    normalizedTitle,
                    TaskStatus.TODO,
                    nextSortOrder++
            ));
        }
    }

    private Reminder insertPlanStartReminder(
            SQLiteDatabase db,
            LearningActionCard card,
            TaskExecutionPlan plan
    ) {
        Reminder reminder = new Reminder();
        reminder.setCardId(card.getId());
        reminder.setTitle(card.getTitle());
        reminder.setRemindTime(plan.getReminderTime());
        reminder.setRemindType(plan.getReminderBeforeMinutes() == 0
                ? "PLAN_START"
                : "PLAN_START_BEFORE_" + plan.getReminderBeforeMinutes() + "_MINUTES");
        reminder.setStatus(ReminderStatus.PENDING);
        reminder.setId(reminderDao.insertReminder(db, reminder));
        return reminder;
    }

    private void replacePlanReminder(
            long cardId,
            List<Reminder> previousReminders,
            Reminder newReminder,
            AppCallback<PlanTaskResult> callback
    ) {
        reminderScheduler.cancelReminders(previousReminders, cancelResult -> {
            boolean previousCancelled = cancelResult.getStatus() == AppResult.Status.SUCCESS
                    && Boolean.TRUE.equals(cancelResult.getData());
            appExecutors.networkIO(() -> checkPlanReminderAvailability(
                    cardId,
                    newReminder,
                    previousCancelled,
                    callback
            ));
        });
    }

    private void checkPlanReminderAvailability(
            long cardId,
            Reminder reminder,
            boolean previousCancelled,
            AppCallback<PlanTaskResult> callback
    ) {
        reminderScheduler.checkAvailability(availabilityResult -> {
            AvailabilityResult availability = availabilityResult.getData();
            if (availabilityResult.getStatus() != AppResult.Status.SUCCESS
                    || availability == null
                    || availability.getStatus() != AvailabilityResult.Status.AVAILABLE) {
                boolean needPermission = availability != null
                        && availability.getStatus() == AvailabilityResult.Status.PERMISSION_DENIED;
                deliverPlanSuccess(callback, new PlanTaskResult(
                        cardId,
                        false,
                        previousCancelled,
                        needPermission,
                        availability == null ? null : availability.getPermissionToRequest(),
                        PlanTaskResult.MESSAGE_REMINDER_UNAVAILABLE
                ));
                return;
            }
            appExecutors.networkIO(() -> schedulePlanReminder(
                    cardId,
                    reminder,
                    previousCancelled,
                    callback
            ));
        });
    }

    private void schedulePlanReminder(
            long cardId,
            Reminder reminder,
            boolean previousCancelled,
            AppCallback<PlanTaskResult> callback
    ) {
        reminderScheduler.scheduleReminder(reminder, scheduleResult -> {
            ScheduleResult result = scheduleResult.getData();
            boolean scheduled = scheduleResult.getStatus() == AppResult.Status.SUCCESS
                    && result != null
                    && result.isSuccess();
            if (!scheduled) {
                deliverPlanSuccess(callback, buildPlanResult(cardId, false, previousCancelled));
                return;
            }
            appExecutors.diskIO(() -> backfillPlanReminder(
                    cardId,
                    reminder,
                    result,
                    previousCancelled,
                    callback
            ));
        });
    }

    private void backfillPlanReminder(
            long cardId,
            Reminder reminder,
            ScheduleResult scheduleResult,
            boolean previousCancelled,
            AppCallback<PlanTaskResult> callback
    ) {
        try {
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            reminderDao.updateExternalInfo(
                    db,
                    reminder.getId(),
                    scheduleResult.getExternalEventId(),
                    scheduleResult.getExternalSource()
            );
        } catch (Exception exception) {
            Log.e(AppConstants.TAG, "Failed to backfill planned reminder " + reminder.getId(), exception);
        }
        deliverPlanSuccess(callback, buildPlanResult(cardId, true, previousCancelled));
    }

    private PlanTaskResult buildPlanResult(
            long cardId,
            boolean reminderScheduled,
            boolean previousCancelled
    ) {
        String message = !reminderScheduled
                ? PlanTaskResult.MESSAGE_REMINDER_FAILED
                : previousCancelled
                ? PlanTaskResult.MESSAGE_SUCCESS
                : PlanTaskResult.MESSAGE_OLD_REMINDER_CANCEL_FAILED;
        return new PlanTaskResult(
                cardId,
                reminderScheduled,
                previousCancelled,
                false,
                null,
                message
        );
    }

    private void replaceStudyPlanReminders(
            int updatedTaskCount,
            List<Reminder> previousReminders,
            List<Reminder> newReminders,
            AppCallback<StudyPlanApplyResult> callback
    ) {
        reminderScheduler.cancelReminders(previousReminders, cancelResult -> {
            boolean cancelled = cancelResult.getStatus() == AppResult.Status.SUCCESS
                    && Boolean.TRUE.equals(cancelResult.getData());
            appExecutors.networkIO(() -> checkStudyPlanReminderAvailability(
                    updatedTaskCount, newReminders, cancelled, callback
            ));
        });
    }

    private void checkStudyPlanReminderAvailability(
            int updatedTaskCount,
            List<Reminder> reminders,
            boolean previousCancelled,
            AppCallback<StudyPlanApplyResult> callback
    ) {
        reminderScheduler.checkAvailability(availabilityResult -> {
            AvailabilityResult availability = availabilityResult.getData();
            if (availabilityResult.getStatus() != AppResult.Status.SUCCESS
                    || availability == null
                    || availability.getStatus() != AvailabilityResult.Status.AVAILABLE) {
                boolean needPermission = availability != null
                        && availability.getStatus() == AvailabilityResult.Status.PERMISSION_DENIED;
                deliverStudyPlanSuccess(callback, new StudyPlanApplyResult(
                        updatedTaskCount, 0, previousCancelled, needPermission,
                        availability == null ? null : availability.getPermissionToRequest(),
                        StudyPlanApplyResult.MESSAGE_REMINDER_UNAVAILABLE
                ));
                return;
            }
            appExecutors.networkIO(() -> scheduleStudyPlanReminder(
                    updatedTaskCount, reminders, 0, 0, previousCancelled, callback
            ));
        });
    }

    private void scheduleStudyPlanReminder(
            int updatedTaskCount,
            List<Reminder> reminders,
            int index,
            int scheduledCount,
            boolean previousCancelled,
            AppCallback<StudyPlanApplyResult> callback
    ) {
        if (index >= reminders.size()) {
            deliverStudyPlanSuccess(callback, buildStudyPlanResult(
                    updatedTaskCount, reminders.size(), scheduledCount, previousCancelled
            ));
            return;
        }
        Reminder reminder = reminders.get(index);
        reminderScheduler.scheduleReminder(reminder, scheduleResult -> {
            ScheduleResult external = scheduleResult.getData();
            boolean scheduled = scheduleResult.getStatus() == AppResult.Status.SUCCESS
                    && external != null && external.isSuccess();
            int nextCount = scheduled ? scheduledCount + 1 : scheduledCount;
            if (scheduled && external.getExternalEventId() != null) {
                appExecutors.diskIO(() -> backfillStudyPlanReminder(reminder, external, () ->
                        appExecutors.networkIO(() -> scheduleStudyPlanReminder(
                                updatedTaskCount, reminders, index + 1, nextCount,
                                previousCancelled, callback
                        ))
                ));
                return;
            }
            appExecutors.networkIO(() -> scheduleStudyPlanReminder(
                    updatedTaskCount, reminders, index + 1, nextCount,
                    previousCancelled, callback
            ));
        });
    }

    private void backfillStudyPlanReminder(
            Reminder reminder,
            ScheduleResult result,
            Runnable completion
    ) {
        try {
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            reminderDao.updateExternalInfo(
                    db, reminder.getId(), result.getExternalEventId(), result.getExternalSource()
            );
        } catch (Exception exception) {
            Log.e(AppConstants.TAG, "Failed to backfill study plan reminder", exception);
        }
        completion.run();
    }

    private StudyPlanApplyResult buildStudyPlanResult(
            int updatedTaskCount,
            int reminderCount,
            int scheduledCount,
            boolean previousCancelled
    ) {
        String message = scheduledCount < reminderCount
                ? StudyPlanApplyResult.MESSAGE_REMINDER_PARTIAL
                : previousCancelled
                ? StudyPlanApplyResult.MESSAGE_SUCCESS
                : StudyPlanApplyResult.MESSAGE_CANCEL_WARNING;
        return new StudyPlanApplyResult(
                updatedTaskCount, scheduledCount, previousCancelled,
                false, null, message
        );
    }

    private void deliverStudyPlanSuccess(
            AppCallback<StudyPlanApplyResult> callback,
            StudyPlanApplyResult result
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
    }

    private void deliverStudyPlanError(
            AppCallback<StudyPlanApplyResult> callback,
            String message,
            Exception exception
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(message, exception)));
    }

    private void deliverPlanSuccess(
            AppCallback<PlanTaskResult> callback,
            PlanTaskResult result
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
    }

    private void deliverPlanEmpty(
            AppCallback<PlanTaskResult> callback,
            String message
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.empty(message)));
    }

    private void deliverPlanError(
            AppCallback<PlanTaskResult> callback,
            String message,
            Exception exception
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(message, exception)));
    }

    private void endTransactionSafely(
            SQLiteDatabase db,
            boolean transactionStarted,
            String operation
    ) {
        if (db == null || !transactionStarted) {
            return;
        }
        try {
            db.endTransaction();
        } catch (Exception exception) {
            Log.e(AppConstants.TAG, "Failed to end " + operation + " transaction", exception);
        }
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

    private void startLearningCardInTransaction(
            long cardId,
            long expectedUpdatedAt,
            String operationId,
            AppCallback<DeleteCardResult> callback
    ) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        try {
            db = dbHelper.getWritableDatabase();
            TaskOperationRecord replay = findReplay(db, operationId, TaskOperationType.START);
            if (replay != null) {
                deliverMutationReplay(callback, replay.getTargetId(), "任务已开始");
                return;
            }
            db.beginTransaction();
            transactionStarted = true;
            LearningActionCard card = taskDao.getCardById(db, cardId);
            if (card == null) {
                appExecutors.mainThread(() -> callback.onResult(AppResult.empty("任务不存在")));
                return;
            }
            long now = System.currentTimeMillis();
            if (hasVersionChanged(card, expectedUpdatedAt)) {
                deliverMutationError(callback, "TASK_STATE_CHANGED");
                return;
            }
            if (!TaskMutationPolicy.canStart(card.getStatus(), card.getDeadline(), now)) {
                deliverMutationError(callback, "TASK_STATE_INVALID");
                return;
            }
            taskDao.updateStatus(db, cardId, TaskStatus.DOING, now);
            taskOperationDao.insertSuccess(
                    db, operationId, TaskOperationType.START, cardId,
                    1, "TASK_STARTED", now
            );
            db.setTransactionSuccessful();
            String message = "任务已开始";
            DeleteCardResult result = new DeleteCardResult(cardId, true, message);
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
        } catch (Exception exception) {
            appExecutors.mainThread(() -> callback.onResult(
                    AppResult.error("开始学习任务失败", exception)
            ));
        } finally {
            endTransactionSafely(db, transactionStarted, "start task");
        }
    }

    private void completeLearningCardInTransaction(
            long cardId,
            long expectedUpdatedAt,
            String operationId,
            AppCallback<DeleteCardResult> callback
    ) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        List<Reminder> reminders;
        try {
            db = dbHelper.getWritableDatabase();
            TaskOperationRecord replay = findReplay(db, operationId, TaskOperationType.COMPLETE);
            if (replay != null) {
                deliverMutationReplay(callback, replay.getTargetId(), "TASK_COMPLETED");
                return;
            }
            reminders = reminderDao.getRemindersByCardId(db, cardId);
            db.beginTransaction();
            transactionStarted = true;
            LearningActionCard card = taskDao.getCardById(db, cardId);
            if (card == null) {
                appExecutors.mainThread(() -> callback.onResult(AppResult.empty("TASK_NOT_FOUND")));
                return;
            }
            if (hasVersionChanged(card, expectedUpdatedAt)) {
                deliverMutationError(callback, "TASK_STATE_CHANGED");
                return;
            }
            if (!TaskMutationPolicy.canComplete(card.getStatus())) {
                deliverMutationError(callback, "TASK_STATE_INVALID");
                return;
            }
            long now = System.currentTimeMillis();
            taskDao.updateStatus(db, cardId, TaskStatus.DONE, now);
            finishActiveFocusSession(db, cardId, now);
            studyPlanBlockDao.deleteFutureBlocksByCardId(db, cardId, now);
            taskOperationDao.insertSuccess(
                    db, operationId, TaskOperationType.COMPLETE, cardId,
                    1, "TASK_COMPLETED", now
            );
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

    private void deleteLearningCardInTransaction(
            long cardId,
            long expectedUpdatedAt,
            String operationId,
            AppCallback<DeleteCardResult> callback
    ) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        List<Reminder> reminders;
        try {
            db = dbHelper.getWritableDatabase();
            TaskOperationRecord replay = findReplay(db, operationId, TaskOperationType.DELETE);
            if (replay != null) {
                deliverMutationReplay(callback, replay.getTargetId(), "任务已删除");
                return;
            }
            LearningActionCard card = taskDao.getCardById(db, cardId);
            if (card == null) {
                DeleteCardResult result = new DeleteCardResult(cardId, true, "任务已不存在");
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
                return;
            }
            if (hasVersionChanged(card, expectedUpdatedAt)) {
                deliverMutationError(callback, "TASK_STATE_CHANGED");
                return;
            }
            reminders = reminderDao.getRemindersByCardId(db, cardId);
            db.beginTransaction();
            transactionStarted = true;
            subTaskDao.deleteSubTasksByCardId(db, cardId);
            reminderDao.deleteRemindersByCardId(db, cardId);
            focusSessionDao.deleteSessionsByCardId(db, cardId);
            studyPlanBlockDao.deleteBlocksByCardId(db, cardId);
            taskDao.deleteCardById(db, cardId);
            taskOperationDao.insertSuccess(
                    db, operationId, TaskOperationType.DELETE, cardId,
                    1, "TASK_DELETED", System.currentTimeMillis()
            );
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

    private void cancelLearningCardInTransaction(
            long cardId,
            long expectedUpdatedAt,
            String operationId,
            AppCallback<DeleteCardResult> callback
    ) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        List<Reminder> reminders;
        try {
            db = dbHelper.getWritableDatabase();
            TaskOperationRecord replay = findReplay(db, operationId, TaskOperationType.CANCEL);
            if (replay != null) {
                deliverMutationReplay(callback, replay.getTargetId(), "任务已取消");
                return;
            }
            LearningActionCard card = taskDao.getCardById(db, cardId);
            if (card == null) {
                appExecutors.mainThread(() -> callback.onResult(AppResult.empty("TASK_NOT_FOUND")));
                return;
            }
            if (hasVersionChanged(card, expectedUpdatedAt)) {
                deliverMutationError(callback, "TASK_STATE_CHANGED");
                return;
            }
            if (!TaskMutationPolicy.canCancel(card.getStatus())) {
                deliverMutationError(callback, "TASK_STATE_INVALID");
                return;
            }
            reminders = reminderDao.getRemindersByCardId(db, cardId);
            db.beginTransaction();
            transactionStarted = true;
            long now = System.currentTimeMillis();
            taskDao.updateStatus(db, cardId, TaskStatus.CANCELED, now);
            finishActiveFocusSession(db, cardId, now);
            studyPlanBlockDao.deleteFutureBlocksByCardId(db, cardId, now);
            taskOperationDao.insertSuccess(
                    db, operationId, TaskOperationType.CANCEL, cardId,
                    1, "TASK_CANCELED", now
            );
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

    private boolean hasVersionChanged(LearningActionCard card, long expectedUpdatedAt) {
        return !TaskMutationPolicy.versionMatches(card.getUpdatedAt(), expectedUpdatedAt);
    }

    private TaskOperationRecord findReplay(
            SQLiteDatabase db,
            String operationId,
            String expectedType
    ) {
        TaskOperationRecord record = taskOperationDao.getById(db, operationId);
        if (record != null && !expectedType.equals(record.getActionType())) {
            throw new IllegalStateException("operationId已用于其他操作");
        }
        return record;
    }

    private void deliverMutationReplay(
            AppCallback<DeleteCardResult> callback,
            long cardId,
            String message
    ) {
        DeleteCardResult result = new DeleteCardResult(cardId, true, message);
        appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
    }

    private void deliverMutationError(
            AppCallback<DeleteCardResult> callback,
            String message
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(message, null)));
    }
}
