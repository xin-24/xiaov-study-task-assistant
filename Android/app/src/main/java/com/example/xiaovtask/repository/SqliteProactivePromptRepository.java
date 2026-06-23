package com.example.xiaovtask.repository;

import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.data.local.DBHelper;
import com.example.xiaovtask.data.local.TaskDao;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.ProactivePrompt;
import com.example.xiaovtask.service.ask.ProactiveMessageGenerator;
import com.example.xiaovtask.util.AppExecutors;

import java.util.List;

/** 从 SQLite 读取任务事实，并在后台生成一条应用内关怀提示。 */
public class SqliteProactivePromptRepository implements ProactivePromptRepository {
    private final DBHelper dbHelper;
    private final TaskDao taskDao;
    private final ProactiveMessageGenerator messageGenerator;
    private final AppExecutors appExecutors;

    public SqliteProactivePromptRepository(
            DBHelper dbHelper,
            TaskDao taskDao,
            ProactiveMessageGenerator messageGenerator,
            AppExecutors appExecutors
    ) {
        this.dbHelper = dbHelper;
        this.taskDao = taskDao;
        this.messageGenerator = messageGenerator;
        this.appExecutors = appExecutors;
    }

    @Override
    public void getProactivePrompt(AppCallback<ProactivePrompt> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> loadTasks(callback));
    }

    private void loadTasks(AppCallback<ProactivePrompt> callback) {
        try {
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            long now = System.currentTimeMillis();
            taskDao.updateExpiredActiveTasksToEnded(db, now, now);
            List<LearningActionCard> tasks = taskDao.queryAllCards(db);
            appExecutors.networkIO(() -> generatePrompt(tasks, callback));
        } catch (Exception exception) {
            deliverError(callback, exception);
        }
    }

    private void generatePrompt(
            List<LearningActionCard> tasks,
            AppCallback<ProactivePrompt> callback
    ) {
        try {
            messageGenerator.generatePrompt(tasks, result ->
                    appExecutors.mainThread(() -> callback.onResult(result))
            );
        } catch (Exception exception) {
            deliverError(callback, exception);
        }
    }

    private void deliverError(AppCallback<ProactivePrompt> callback, Exception exception) {
        Log.e(AppConstants.TAG, "Failed to generate proactive prompt", exception);
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(null, exception)));
    }
}
