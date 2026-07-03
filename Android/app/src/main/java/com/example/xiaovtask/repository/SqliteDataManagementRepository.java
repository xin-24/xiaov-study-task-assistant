package com.example.xiaovtask.repository;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.util.Log;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.data.local.ChatMessageDao;
import com.example.xiaovtask.data.local.DBHelper;
import com.example.xiaovtask.data.local.FocusSessionDao;
import com.example.xiaovtask.data.local.ReminderDao;
import com.example.xiaovtask.data.local.SubTaskDao;
import com.example.xiaovtask.data.local.StudyPlanBlockDao;
import com.example.xiaovtask.data.local.TaskDao;
import com.example.xiaovtask.data.local.TaskOperationDao;
import com.example.xiaovtask.model.ClearLearningDataResult;
import com.example.xiaovtask.model.FocusSession;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.model.SubTask;
import com.example.xiaovtask.service.reminder.ReminderScheduler;
import com.example.xiaovtask.util.AppExecutors;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class SqliteDataManagementRepository implements DataManagementRepository {
    private final Context appContext;
    private final DBHelper dbHelper;
    private final TaskDao taskDao;
    private final SubTaskDao subTaskDao;
    private final ReminderDao reminderDao;
    private final FocusSessionDao focusSessionDao;
    private final ChatMessageDao chatMessageDao;
    private final TaskOperationDao taskOperationDao;
    private final StudyPlanBlockDao studyPlanBlockDao;
    private final ReminderScheduler reminderScheduler;
    private final AppExecutors appExecutors;

    public SqliteDataManagementRepository(
            Context context,
            DBHelper dbHelper,
            TaskDao taskDao,
            SubTaskDao subTaskDao,
            ReminderDao reminderDao,
            FocusSessionDao focusSessionDao,
            ChatMessageDao chatMessageDao,
            TaskOperationDao taskOperationDao,
            StudyPlanBlockDao studyPlanBlockDao,
            ReminderScheduler reminderScheduler,
            AppExecutors appExecutors
    ) {
        this.appContext = context.getApplicationContext();
        this.dbHelper = dbHelper;
        this.taskDao = taskDao;
        this.subTaskDao = subTaskDao;
        this.reminderDao = reminderDao;
        this.focusSessionDao = focusSessionDao;
        this.chatMessageDao = chatMessageDao;
        this.taskOperationDao = taskOperationDao;
        this.studyPlanBlockDao = studyPlanBlockDao;
        this.reminderScheduler = reminderScheduler;
        this.appExecutors = appExecutors;
    }

    @Override
    public void exportLearningData(Uri destination, AppCallback<Boolean> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> loadExportSnapshot(destination, callback));
    }

    private void loadExportSnapshot(Uri destination, AppCallback<Boolean> callback) {
        try {
            SQLiteDatabase db = dbHelper.getReadableDatabase();
            List<LearningActionCard> tasks = taskDao.queryAllCards(db);
            for (LearningActionCard task : tasks) {
                task.getSubtasks().addAll(subTaskDao.getSubtasksByCardId(db, task.getId()));
                task.getReminders().addAll(reminderDao.getRemindersByCardId(db, task.getId()));
            }
            List<FocusSession> sessions = focusSessionDao.queryAllSessions(db);
            appExecutors.networkIO(() -> writeExport(destination, tasks, sessions, callback));
        } catch (Exception exception) {
            reportExportError(exception, callback);
        }
    }

    private void writeExport(
            Uri destination,
            List<LearningActionCard> tasks,
            List<FocusSession> sessions,
            AppCallback<Boolean> callback
    ) {
        try (OutputStream stream = appContext.getContentResolver().openOutputStream(destination)) {
            if (stream == null) {
                throw new IOException("Unable to open export destination");
            }
            try (OutputStreamWriter writer = new OutputStreamWriter(stream, StandardCharsets.UTF_8)) {
                writer.write(buildExportJson(tasks, sessions).toString(2));
            }
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(true)));
        } catch (Exception exception) {
            reportExportError(exception, callback);
        }
    }

    private JSONObject buildExportJson(
            List<LearningActionCard> tasks,
            List<FocusSession> sessions
    ) throws Exception {
        JSONObject root = new JSONObject();
        root.put("schema_version", 1);
        root.put("exported_at", System.currentTimeMillis());
        JSONArray taskArray = new JSONArray();
        for (LearningActionCard task : tasks) {
            taskArray.put(toTaskJson(task));
        }
        JSONArray focusArray = new JSONArray();
        for (FocusSession session : sessions) {
            focusArray.put(toFocusJson(session));
        }
        root.put("tasks", taskArray);
        root.put("focus_sessions", focusArray);
        return root;
    }

    private JSONObject toTaskJson(LearningActionCard task) throws Exception {
        JSONObject json = new JSONObject();
        json.put("id", task.getId());
        json.put("title", task.getTitle());
        json.put("course", task.getCourse());
        json.put("status", task.getStatus());
        json.put("latest_start_time", task.getLatestStartTime());
        json.put("deadline", task.getDeadline());
        json.put("source_type", task.getSourceType());
        json.put("evidence_text", task.getEvidenceText());
        json.put("ai_inference", task.getAiInference());
        json.put("submit_entry", task.getSubmitEntry());
        json.put("clarification_notes", task.getClarificationNotes());
        json.put("confidence_json", task.getConfidenceJson());
        json.put("materials_json", task.getMaterialsJson());
        json.put("urgency", task.getUrgency());
        json.put("estimated_duration_minutes", nullable(task.getEstimatedDurationMinutes()));
        json.put("planned_start_time", nullable(task.getPlannedStartTime()));
        json.put("planned_end_time", nullable(task.getPlannedEndTime()));
        json.put("last_progress_at", nullable(task.getLastProgressAt()));
        json.put("created_at", task.getCreatedAt());
        json.put("updated_at", task.getUpdatedAt());
        json.put("completed_at", nullable(task.getCompletedAt()));
        json.put("subtasks", toSubTaskJson(task.getSubtasks()));
        json.put("reminders", toReminderJson(task.getReminders()));
        return json;
    }

    private JSONArray toSubTaskJson(List<SubTask> subTasks) throws Exception {
        JSONArray array = new JSONArray();
        for (SubTask subTask : subTasks) {
            JSONObject json = new JSONObject();
            json.put("id", subTask.getId());
            json.put("title", subTask.getTitle());
            json.put("status", subTask.getStatus());
            json.put("sort_order", subTask.getSortOrder());
            array.put(json);
        }
        return array;
    }

    private JSONArray toReminderJson(List<Reminder> reminders) throws Exception {
        JSONArray array = new JSONArray();
        for (Reminder reminder : reminders) {
            JSONObject json = new JSONObject();
            json.put("id", reminder.getId());
            json.put("title", reminder.getTitle());
            json.put("remind_time", reminder.getRemindTime());
            json.put("remind_type", reminder.getRemindType());
            json.put("status", reminder.getStatus());
            json.put("external_event_id", nullable(reminder.getExternalEventId()));
            json.put("external_source", nullable(reminder.getExternalSource()));
            array.put(json);
        }
        return array;
    }

    private JSONObject toFocusJson(FocusSession session) throws Exception {
        JSONObject json = new JSONObject();
        json.put("id", session.getId());
        json.put("card_id", session.getCardId());
        json.put("start_time", session.getStartTime());
        json.put("end_time", nullable(session.getEndTime()));
        json.put("planned_minutes", session.getPlannedMinutes());
        json.put("actual_minutes", session.getActualMinutes());
        json.put("status", session.getStatus());
        return json;
    }

    private Object nullable(Object value) {
        return value == null ? JSONObject.NULL : value;
    }

    private void reportExportError(Exception exception, AppCallback<Boolean> callback) {
        Log.e(AppConstants.TAG, "Export learning data failed", exception);
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(
                appContext.getString(R.string.mine_export_error),
                exception
        )));
    }

    @Override
    public void clearLearningData(AppCallback<ClearLearningDataResult> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> clearDatabase(callback));
    }

    private void clearDatabase(AppCallback<ClearLearningDataResult> callback) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        List<Reminder> reminders;
        try {
            db = dbHelper.getWritableDatabase();
            reminders = reminderDao.getAllReminders(db);
            db.beginTransaction();
            transactionStarted = true;
            subTaskDao.deleteAllSubTasks(db);
            reminderDao.deleteAllReminders(db);
            focusSessionDao.deleteAllSessions(db);
            chatMessageDao.deleteAllMessages(db);
            taskOperationDao.deleteAll(db);
            studyPlanBlockDao.deleteAll(db);
            taskDao.deleteAllCards(db);
            db.setTransactionSuccessful();
        } catch (Exception exception) {
            reportClearError(exception, callback);
            return;
        } finally {
            endTransactionSafely(db, transactionStarted);
        }
        cancelClearedReminders(reminders, callback);
    }

    private void cancelClearedReminders(
            List<Reminder> reminders,
            AppCallback<ClearLearningDataResult> callback
    ) {
        if (reminders.isEmpty()) {
            reportClearSuccess(true, callback);
            return;
        }
        appExecutors.networkIO(() -> reminderScheduler.cancelReminders(reminders, result -> {
            boolean cancelled = result.getStatus() == AppResult.Status.SUCCESS
                    && Boolean.TRUE.equals(result.getData());
            reportClearSuccess(cancelled, callback);
        }));
    }

    private void reportClearSuccess(
            boolean remindersCancelled,
            AppCallback<ClearLearningDataResult> callback
    ) {
        String message = appContext.getString(remindersCancelled
                ? R.string.mine_clear_success
                : R.string.mine_clear_reminder_warning);
        ClearLearningDataResult result = new ClearLearningDataResult(
                remindersCancelled,
                message
        );
        appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
    }

    private void reportClearError(
            Exception exception,
            AppCallback<ClearLearningDataResult> callback
    ) {
        Log.e(AppConstants.TAG, "Clear learning data failed", exception);
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(
                appContext.getString(R.string.mine_clear_error),
                exception
        )));
    }

    private void endTransactionSafely(SQLiteDatabase db, boolean transactionStarted) {
        if (db == null || !transactionStarted) {
            return;
        }
        try {
            db.endTransaction();
        } catch (Exception exception) {
            Log.e(AppConstants.TAG, "Failed to end clear-data transaction", exception);
        }
    }
}
