package com.example.xiaovtask.util;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

import com.example.xiaovtask.R;

@SuppressWarnings("deprecation")
public final class NotificationUtil {
    private static final String CHANNEL_ID = "xiaov_task_reminder";
    private static final String CHANNEL_NAME = "学习任务提醒";
    private static final int BASE_NOTIFICATION_ID = 1000;

    private NotificationUtil() {
    }

    /**
     * 显示任务提醒通知。
     *
     * @param context    上下文
     * @param reminderId 提醒ID，用于生成唯一通知ID
     * @param title      任务标题
     * @param remindType 提醒类型，如 BEFORE_1440_MINUTES / BEFORE_120_MINUTES 等
     */
    public static void showTaskReminder(Context context, long reminderId, String title, String remindType) {
        if (!PermissionUtil.hasPostNotificationPermission(context)) {
            return;
        }
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            manager.createNotificationChannel(channel);
        }
        String notificationTitle = buildNotificationTitle(title, remindType);
        String notificationContent = buildNotificationContent(title, remindType);
        int notificationId = BASE_NOTIFICATION_ID + (int) (reminderId % 10000);

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);
        builder.setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(notificationTitle)
                .setContentText(notificationContent)
                .setAutoCancel(true);
        manager.notify(notificationId, builder.build());
    }

    /**
     * 兼容旧调用方式。
     */
    public static void showTaskReminder(Context context, String title, String content) {
        showTaskReminder(context, System.currentTimeMillis(), title, "BEFORE_60_MINUTES");
    }

    private static String buildNotificationTitle(String title, String remindType) {
        if (remindType == null) {
            return "⏰ 学习任务提醒";
        }
        switch (remindType) {
            case "BEFORE_1440_MINUTES":
                return "📅 明天截止提醒";
            case "BEFORE_120_MINUTES":
                return "🚨 即将截止提醒";
            case "BEFORE_30_MINUTES":
                return "🚨 紧急截止提醒";
            default:
                return "⏰ 学习任务提醒";
        }
    }

    private static String buildNotificationContent(String title, String remindType) {
        if (remindType == null) {
            return "「" + title + "」需要关注";
        }
        switch (remindType) {
            case "BEFORE_1440_MINUTES":
                return "「" + title + "」明天截止，请尽早完成";
            case "BEFORE_120_MINUTES":
                return "「" + title + "」还有2小时截止！";
            case "BEFORE_30_MINUTES":
                return "「" + title + "」还有30分钟截止！！";
            default:
                return "「" + title + "」需要开始准备了";
        }
    }
}
