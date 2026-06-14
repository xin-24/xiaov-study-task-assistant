package com.example.xiaovtask.repository;

import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.ReminderStatus;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.data.local.DBHelper;
import com.example.xiaovtask.data.local.ReminderDao;
import com.example.xiaovtask.data.local.SubTaskDao;
import com.example.xiaovtask.data.local.TaskDao;
import com.example.xiaovtask.model.AvailabilityResult;
import com.example.xiaovtask.model.DeleteCardResult;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.model.SaveCardResult;
import com.example.xiaovtask.model.ScheduleResult;
import com.example.xiaovtask.model.SubTask;
import com.example.xiaovtask.service.reminder.ReminderScheduler;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.LogUtil;

import java.util.ArrayList;
import java.util.List;

public class LocalTaskRepository implements TaskRepository {
    private static final long HOUR_IN_MILLIS = 60L * 60L * 1000L;

    private final DBHelper dbHelper;
    private final TaskDao taskDao;
    private final SubTaskDao subTaskDao;
    private final ReminderDao reminderDao;
    private final ReminderScheduler reminderScheduler;
    private final AppExecutors appExecutors;

    public LocalTaskRepository(
            DBHelper dbHelper,
            TaskDao taskDao,
            SubTaskDao subTaskDao,
            ReminderDao reminderDao,
            ReminderScheduler reminderScheduler,
            AppExecutors appExecutors
    ) {
        this.dbHelper = dbHelper;
        this.taskDao = taskDao;
        this.subTaskDao = subTaskDao;
        this.reminderDao = reminderDao;
        this.reminderScheduler = reminderScheduler;
        this.appExecutors = appExecutors;
    }

    @Override
    public void saveRecognitionResult(RecognitionResult result, AppCallback<SaveCardResult> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> saveRecognitionResultInTransaction(result, callback));
    }

    @Override
    public void getAllCards(AppCallback<List<LearningActionCard>> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> {
            try {
                SQLiteDatabase db = dbHelper.getReadableDatabase();
                List<LearningActionCard> cards = taskDao.getAllCards(db);
                for (LearningActionCard card : cards) {
                    card.setSubtasks(subTaskDao.getSubTasksByCardId(db, card.getId()));
                }
                if (cards.isEmpty()) {
                    appExecutors.mainThread(() -> callback.onResult(AppResult.empty("暂无学习行动卡")));
                    return;
                }
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(cards)));
            } catch (Exception exception) {
                LogUtil.e("Get all cards failed", exception);
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("读取学习行动卡失败", exception)
                ));
            }
        });
    }

    @Override
    public void getCardById(long cardId, AppCallback<LearningActionCard> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> {
            try {
                SQLiteDatabase db = dbHelper.getReadableDatabase();
                LearningActionCard card = taskDao.getCardById(db, cardId);
                if (card == null) {
                    appExecutors.mainThread(() -> callback.onResult(AppResult.empty("学习行动卡不存在")));
                    return;
                }
                card.setSubtasks(subTaskDao.getSubTasksByCardId(db, cardId));
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(card)));
            } catch (Exception exception) {
                LogUtil.e("Get card by id failed", exception);
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("读取学习行动卡失败", exception)
                ));
            }
        });
    }

    @Override
    public void deleteCard(long cardId, AppCallback<DeleteCardResult> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> deleteCardInTransaction(cardId, callback));
    }

    private void saveRecognitionResultInTransaction(
            RecognitionResult result,
            AppCallback<SaveCardResult> callback
    ) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        long cardId;
        List<Reminder> reminders = new ArrayList<>();
        try {
            db = dbHelper.getWritableDatabase();
            db.beginTransaction();
            transactionStarted = true;

            LearningActionCard card = buildCard(result);
            cardId = taskDao.insertCard(db, card);
            insertSubTasks(db, cardId, result.getSuggestedSubtasks());
            reminders = insertReminders(db, cardId, result);

            db.setTransactionSuccessful();
        } catch (Exception exception) {
            LogUtil.e("Save recognition result failed", exception);
            appExecutors.mainThread(() -> callback.onResult(
                    AppResult.error("保存学习行动卡失败", exception)
            ));
            return;
        } finally {
            if (db != null && transactionStarted) {
                try {
                    db.endTransaction();
                } catch (Exception endException) {
                    LogUtil.e("End save card transaction failed", endException);
                }
            }
        }

        if (reminders.isEmpty()) {
            SaveCardResult saveResult = new SaveCardResult(cardId, false, false, null, "学习行动卡已保存");
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(saveResult)));
            return;
        }
        scheduleSavedReminders(cardId, reminders, callback);
    }

    private void deleteCardInTransaction(long cardId, AppCallback<DeleteCardResult> callback) {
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
            taskDao.deleteCard(db, cardId);

            db.setTransactionSuccessful();
        } catch (Exception exception) {
            LogUtil.e("Delete card failed", exception);
            appExecutors.mainThread(() -> callback.onResult(
                    AppResult.error("删除学习行动卡失败", exception)
            ));
            return;
        } finally {
            if (db != null && transactionStarted) {
                try {
                    db.endTransaction();
                } catch (Exception endException) {
                    LogUtil.e("End delete card transaction failed", endException);
                }
            }
        }

        reminderScheduler.cancelReminders(reminders, result -> {
            boolean cancelled = result.getStatus() == AppResult.Status.SUCCESS && Boolean.TRUE.equals(result.getData());
            String message = cancelled ? "任务已删除" : "任务已删除，但提醒取消失败";
            DeleteCardResult deleteResult = new DeleteCardResult(cardId, cancelled, message);
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(deleteResult)));
        });
    }

    private LearningActionCard buildCard(RecognitionResult result) {
        long now = System.currentTimeMillis();
        LearningActionCard card = new LearningActionCard();
        card.setSourceEvidenceId(result.getEvidenceId());
        card.setCourse(result.getCourse());
        card.setTitle(result.getTask());
        card.setDeadline(result.getDeadline());
        card.setMaterials(result.getMaterials());
        card.setEntryUrl(result.getEntry());
        card.setConfidenceScore(result.getConfidenceScore());
        card.setReminderPolicy(result.getSuggestedReminderPolicy());
        card.setStatus(TaskStatus.TODO);
        card.setCreatedAt(now);
        card.setUpdatedAt(now);
        return card;
    }

    private void insertSubTasks(SQLiteDatabase db, long cardId, List<String> suggestedSubtasks) {
        for (int i = 0; i < suggestedSubtasks.size(); i++) {
            SubTask subTask = new SubTask(0, cardId, suggestedSubtasks.get(i), TaskStatus.TODO, i);
            subTaskDao.insertSubTask(db, subTask);
        }
    }

    private List<Reminder> insertReminders(SQLiteDatabase db, long cardId, RecognitionResult result) {
        List<Reminder> reminders = new ArrayList<>();
        if (result.getSuggestedReminderPolicy() == null) {
            return reminders;
        }
        List<Integer> beforeHours = result.getSuggestedReminderPolicy().getBeforeHours();
        for (Integer beforeHour : beforeHours) {
            Reminder reminder = new Reminder();
            reminder.setCardId(cardId);
            reminder.setTitle(result.getTask());
            reminder.setRemindTime(result.getDeadline() - beforeHour * HOUR_IN_MILLIS);
            reminder.setRemindType("BEFORE_" + beforeHour + "_HOURS");
            reminder.setStatus(ReminderStatus.PENDING);
            long reminderId = reminderDao.insertReminder(db, reminder);
            reminder.setId(reminderId);
            reminders.add(reminder);
        }
        return reminders;
    }

    private void scheduleSavedReminders(
            long cardId,
            List<Reminder> reminders,
            AppCallback<SaveCardResult> callback
    ) {
        reminderScheduler.checkAvailability(availabilityResult -> {
            if (availabilityResult.getStatus() == AppResult.Status.ERROR) {
                SaveCardResult result = new SaveCardResult(
                        cardId,
                        false,
                        false,
                        null,
                        "学习行动卡已保存，提醒能力检查失败"
                );
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
                return;
            }
            AvailabilityResult availability = availabilityResult.getData();
            if (availability == null || availability.getStatus() != AvailabilityResult.Status.AVAILABLE) {
                SaveCardResult result = new SaveCardResult(
                        cardId,
                        false,
                        true,
                        availability == null ? null : availability.getPermissionToRequest(),
                        availability == null ? "学习行动卡已保存，提醒暂不可用" : availability.getMessage()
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
                    allScheduled ? "学习行动卡已保存，提醒已设置" : "学习行动卡已保存，部分提醒设置失败"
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
                    } catch (Exception exception) {
                        LogUtil.e("Update reminder external info failed", exception);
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
}
