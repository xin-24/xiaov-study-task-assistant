package com.example.xiaovtask.service.reminder;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.model.AvailabilityResult;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.model.ScheduleResult;
import com.example.xiaovtask.receiver.ReminderReceiver;
import com.example.xiaovtask.util.AppExecutors;

import java.util.List;

public class AlarmReminderScheduler implements ReminderScheduler {
    private final Context appContext;
    private final AppExecutors appExecutors;

    public AlarmReminderScheduler(Context context, AppExecutors appExecutors) {
        this.appContext = context.getApplicationContext();
        this.appExecutors = appExecutors;
    }

    @Override
    public void checkAvailability(AppCallback<AvailabilityResult> callback) {
        appExecutors.networkIO(() -> {
            AlarmManager alarmManager = (AlarmManager) appContext.getSystemService(Context.ALARM_SERVICE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    && alarmManager != null
                    && !alarmManager.canScheduleExactAlarms()) {
                AvailabilityResult result = new AvailabilityResult(
                        AvailabilityResult.Status.PERMISSION_DENIED,
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        "需要开启精确闹钟权限"
                );
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
                return;
            }
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(AvailabilityResult.available())));
        });
    }

    @Override
    public void scheduleReminder(Reminder reminder, AppCallback<ScheduleResult> callback) {
        appExecutors.networkIO(() -> {
            try {
                AlarmManager alarmManager = (AlarmManager) appContext.getSystemService(Context.ALARM_SERVICE);
                PendingIntent pendingIntent = createPendingIntent(reminder.getId(), PendingIntent.FLAG_UPDATE_CURRENT);
                if (alarmManager == null) {
                    ScheduleResult result = new ScheduleResult(false, null, null, "提醒服务不可用");
                    appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
                    return;
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            reminder.getRemindTime(),
                            pendingIntent
                    );
                } else {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, reminder.getRemindTime(), pendingIntent);
                }
                ScheduleResult result = new ScheduleResult(true, String.valueOf(reminder.getId()), "ALARM_MANAGER", "提醒已设置");
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
            } catch (Exception exception) {
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("提醒设置失败", exception)
                ));
            }
        });
    }

    @Override
    public void cancelReminder(long reminderId, AppCallback<Boolean> callback) {
        appExecutors.networkIO(() -> {
            try {
                AlarmManager alarmManager = (AlarmManager) appContext.getSystemService(Context.ALARM_SERVICE);
                PendingIntent pendingIntent = createPendingIntent(reminderId, PendingIntent.FLAG_NO_CREATE);
                if (alarmManager != null && pendingIntent != null) {
                    alarmManager.cancel(pendingIntent);
                    pendingIntent.cancel();
                }
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(true)));
            } catch (Exception exception) {
                Log.e(AppConstants.TAG, "取消提醒失败: " + reminderId, exception);
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("取消提醒失败", exception)
                ));
            }
        });
    }

    @Override
    public void cancelReminders(List<Reminder> reminders, AppCallback<Boolean> callback) {
        appExecutors.networkIO(() -> {
            if (reminders == null || reminders.isEmpty()) {
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(true)));
                return;
            }
            cancelReminderAtIndex(reminders, 0, true, callback);
        });
    }

    private void cancelReminderAtIndex(
            List<Reminder> reminders,
            int index,
            boolean allCancelled,
            AppCallback<Boolean> callback
    ) {
        if (index >= reminders.size()) {
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(allCancelled)));
            return;
        }
        cancelReminder(reminders.get(index).getId(), result -> {
            boolean reminderCancelled = result.getStatus() == AppResult.Status.SUCCESS
                    && Boolean.TRUE.equals(result.getData());
            // Continue cancelling remaining reminders so Repository can return a partial-failure result.
            appExecutors.networkIO(() -> cancelReminderAtIndex(
                    reminders,
                    index + 1,
                    allCancelled && reminderCancelled,
                    callback
            ));
        });
    }

    private PendingIntent createPendingIntent(long reminderId, int flag) {
        Intent intent = new Intent(appContext, ReminderReceiver.class);
        intent.putExtra(AppConstants.EXTRA_REMINDER_ID, reminderId);
        int flags = flag;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getBroadcast(appContext, (int) reminderId, intent, flags);
    }
}
