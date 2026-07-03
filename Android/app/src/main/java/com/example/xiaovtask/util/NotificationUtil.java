package com.example.xiaovtask.util;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import com.example.xiaovtask.R;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.ui.auth.AuthActivity;

@SuppressWarnings("deprecation")
public final class NotificationUtil {
    private static final String CHANNEL_ID = "xiaov_task_reminder_v2";

    private NotificationUtil() {
    }

    /**
     * 显示高优先级任务提醒；返回 false 表示权限、系统服务或通知调用不可用。
     */
    public static boolean showTaskReminder(
            Context context,
            long reminderId,
            String title,
            String remindType
    ) {
        Context appContext = context.getApplicationContext();
        if (!PermissionUtil.canShowNotifications(appContext)) {
            return false;
        }
        NotificationManager manager = (NotificationManager) appContext.getSystemService(
                Context.NOTIFICATION_SERVICE
        );
        if (manager == null) {
            return false;
        }
        try {
            ensureReminderChannel(appContext, manager);
            int notificationId = (int) (reminderId ^ (reminderId >>> 32));
            Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? new Notification.Builder(appContext, CHANNEL_ID)
                    : new Notification.Builder(appContext);
            builder.setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(buildNotificationTitle(appContext, remindType))
                    .setContentText(buildNotificationContent(appContext, title, remindType))
                    .setContentIntent(createContentIntent(appContext, reminderId))
                    .setCategory(Notification.CATEGORY_REMINDER)
                    .setPriority(Notification.PRIORITY_HIGH)
                    .setVisibility(Notification.VISIBILITY_PRIVATE)
                    .setAutoCancel(true);
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                builder.setDefaults(Notification.DEFAULT_ALL);
            }
            manager.notify(notificationId, builder.build());
            return true;
        } catch (Exception exception) {
            Log.e(AppConstants.TAG, "显示提醒通知失败: " + reminderId, exception);
            return false;
        }
    }

    public static boolean showTaskReminder(Context context, String title, String content) {
        return showTaskReminder(context, System.currentTimeMillis(), title, "BEFORE_60_MINUTES");
    }

    private static void ensureReminderChannel(Context context, NotificationManager manager) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_HIGH
        );
        channel.setDescription(context.getString(R.string.reminder_channel_description));
        channel.enableVibration(true);
        manager.createNotificationChannel(channel);
    }

    private static PendingIntent createContentIntent(Context context, long reminderId) {
        Intent intent = new Intent(context, AuthActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(context, (int) reminderId, intent, flags);
    }

    private static String buildNotificationTitle(Context context, String remindType) {
        if ("BEFORE_1440_MINUTES".equals(remindType)) {
            return context.getString(R.string.reminder_title_tomorrow);
        }
        if ("BEFORE_120_MINUTES".equals(remindType)) {
            return context.getString(R.string.reminder_title_due_soon);
        }
        if ("BEFORE_30_MINUTES".equals(remindType)) {
            return context.getString(R.string.reminder_title_urgent);
        }
        if (remindType != null && remindType.startsWith("PLAN_START")) {
            return context.getString(R.string.reminder_title_plan_start);
        }
        if ("AT_DEADLINE".equals(remindType)) {
            return context.getString(R.string.reminder_title_deadline);
        }
        return context.getString(R.string.reminder_title_default);
    }

    private static String buildNotificationContent(Context context, String title, String remindType) {
        if ("BEFORE_1440_MINUTES".equals(remindType)) {
            return context.getString(R.string.reminder_content_tomorrow, title);
        }
        if ("BEFORE_120_MINUTES".equals(remindType)) {
            return context.getString(R.string.reminder_content_two_hours, title);
        }
        if ("BEFORE_30_MINUTES".equals(remindType)) {
            return context.getString(R.string.reminder_content_thirty_minutes, title);
        }
        if ("PLAN_START".equals(remindType)) {
            return context.getString(R.string.reminder_content_plan_start, title);
        }
        if ("AT_DEADLINE".equals(remindType)) {
            return context.getString(R.string.reminder_content_deadline, title);
        }
        int planReminderMinutes = parsePlanReminderMinutes(remindType);
        if (planReminderMinutes > 0) {
            return context.getString(
                    R.string.reminder_content_plan_start_soon,
                    title,
                    planReminderMinutes
            );
        }
        return context.getString(R.string.reminder_content_default, title);
    }

    private static int parsePlanReminderMinutes(String remindType) {
        String prefix = "PLAN_START_BEFORE_";
        String suffix = "_MINUTES";
        if (remindType == null
                || !remindType.startsWith(prefix)
                || !remindType.endsWith(suffix)) {
            return 0;
        }
        String value = remindType.substring(prefix.length(), remindType.length() - suffix.length());
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }
}
