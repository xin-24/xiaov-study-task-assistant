package com.example.xiaovtask.service.reminder;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.model.AvailabilityResult;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.model.ScheduleResult;
import com.example.xiaovtask.receiver.ReminderReceiver;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.PermissionUtil;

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
            AvailabilityResult result = resolveAvailability();
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
        });
    }

    private AvailabilityResult resolveAvailability() {
        AlarmManager alarmManager = (AlarmManager) appContext.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return unavailable(R.string.reminder_service_unavailable);
        }
        if (!PermissionUtil.hasPostNotificationPermission(appContext)) {
            return permissionDenied(
                    Manifest.permission.POST_NOTIFICATIONS,
                    R.string.reminder_notification_permission_required
            );
        }
        if (!PermissionUtil.areAppNotificationsEnabled(appContext)) {
            return permissionDenied(
                    AppConstants.ACTION_APP_NOTIFICATION_SETTINGS,
                    R.string.reminder_notifications_disabled
            );
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && !alarmManager.canScheduleExactAlarms()) {
            return permissionDenied(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    R.string.reminder_exact_alarm_required
            );
        }
        return AvailabilityResult.available();
    }

    private AvailabilityResult permissionDenied(String permission, int messageResId) {
        return new AvailabilityResult(
                AvailabilityResult.Status.PERMISSION_DENIED,
                permission,
                appContext.getString(messageResId)
        );
    }

    private AvailabilityResult unavailable(int messageResId) {
        return new AvailabilityResult(
                AvailabilityResult.Status.FEATURE_UNAVAILABLE,
                null,
                appContext.getString(messageResId)
        );
    }

    @Override
    public void scheduleReminder(Reminder reminder, AppCallback<ScheduleResult> callback) {
        appExecutors.networkIO(() -> {
            try {
                AlarmManager alarmManager = (AlarmManager) appContext.getSystemService(Context.ALARM_SERVICE);
                PendingIntent pendingIntent = createPendingIntent(reminder.getId(), PendingIntent.FLAG_UPDATE_CURRENT);
                if (alarmManager == null) {
                    ScheduleResult result = failedSchedule(R.string.reminder_service_unavailable);
                    appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
                    return;
                }
                if (reminder.getRemindTime() <= System.currentTimeMillis()) {
                    ScheduleResult result = failedSchedule(R.string.reminder_time_passed);
                    appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
                    return;
                }
                alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        reminder.getRemindTime(),
                        pendingIntent
                );
                ScheduleResult result = new ScheduleResult(
                        true,
                        String.valueOf(reminder.getId()),
                        "ALARM_MANAGER",
                        appContext.getString(R.string.reminder_scheduled)
                );
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
            } catch (Exception exception) {
                Log.e(AppConstants.TAG, "设置提醒失败: " + reminder.getId(), exception);
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error(appContext.getString(R.string.reminder_schedule_failed), exception)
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
                        AppResult.error(appContext.getString(R.string.reminder_cancel_failed), exception)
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
        intent.setAction(AppConstants.ACTION_REMINDER_ALARM);
        intent.putExtra(AppConstants.EXTRA_REMINDER_ID, reminderId);
        int flags = flag;
        flags |= PendingIntent.FLAG_IMMUTABLE;
        int requestCode = (int) (reminderId ^ (reminderId >>> 32));
        return PendingIntent.getBroadcast(appContext, requestCode, intent, flags);
    }

    private ScheduleResult failedSchedule(int messageResId) {
        return new ScheduleResult(false, null, null, appContext.getString(messageResId));
    }
}
