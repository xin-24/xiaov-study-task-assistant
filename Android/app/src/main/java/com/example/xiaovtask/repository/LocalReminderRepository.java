package com.example.xiaovtask.repository;

import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.data.local.DBHelper;
import com.example.xiaovtask.data.local.ReminderDao;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.LogUtil;

public class LocalReminderRepository implements ReminderRepository {
    private final DBHelper dbHelper;
    private final ReminderDao reminderDao;
    private final AppExecutors appExecutors;

    public LocalReminderRepository(DBHelper dbHelper, ReminderDao reminderDao, AppExecutors appExecutors) {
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
                LogUtil.e("Get reminder by id failed", exception);
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("读取提醒失败", exception)
                ));
            }
        });
    }
}
