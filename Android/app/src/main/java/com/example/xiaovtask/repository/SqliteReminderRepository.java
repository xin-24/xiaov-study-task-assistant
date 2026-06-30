package com.example.xiaovtask.repository;

import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.data.local.DBHelper;
import com.example.xiaovtask.data.local.ReminderDao;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.util.AppExecutors;

import java.util.List;

public class SqliteReminderRepository implements ReminderRepository {
    private final DBHelper dbHelper;
    private final ReminderDao reminderDao;
    private final AppExecutors appExecutors;

    public SqliteReminderRepository(DBHelper dbHelper, ReminderDao reminderDao, AppExecutors appExecutors) {
        this.dbHelper = dbHelper;
        this.reminderDao = reminderDao;
        this.appExecutors = appExecutors;
    }

    @Override
    public void getReminderById(long reminderId, AppCallback<Reminder> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> {
            try {
                SQLiteDatabase db = dbHelper.getReadableDatabase();
                Reminder reminder = reminderDao.getReminderById(db, reminderId);
                if (reminder == null) {
                    appExecutors.mainThread(() -> callback.onResult(AppResult.empty("提醒不存在")));
                    return;
                }
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(reminder)));
            } catch (Exception exception) {
                Log.e(AppConstants.TAG, "读取提醒失败: " + reminderId, exception);
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("读取提醒失败", exception)
                ));
            }
        });
    }

    @Override
    public void getPendingReminders(AppCallback<List<Reminder>> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> {
            try {
                SQLiteDatabase db = dbHelper.getReadableDatabase();
                List<Reminder> reminders = reminderDao.getPendingReminders(db);
                if (reminders.isEmpty()) {
                    appExecutors.mainThread(() -> callback.onResult(AppResult.empty("暂无待恢复提醒")));
                    return;
                }
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(reminders)));
            } catch (Exception exception) {
                Log.e(AppConstants.TAG, "读取待恢复提醒失败", exception);
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("读取待恢复提醒失败", exception)
                ));
            }
        });
    }

    @Override
    public void markReminderFired(long reminderId, AppCallback<Boolean> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> {
            try {
                SQLiteDatabase db = dbHelper.getWritableDatabase();
                boolean updated = reminderDao.markReminderFired(db, reminderId) > 0;
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(updated)));
            } catch (Exception exception) {
                Log.e(AppConstants.TAG, "更新提醒触发状态失败: " + reminderId, exception);
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("更新提醒状态失败", exception)
                ));
            }
        });
    }
}
