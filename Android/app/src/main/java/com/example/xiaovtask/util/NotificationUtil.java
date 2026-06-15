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
    private static final int NOTIFICATION_ID = 1001;

    private NotificationUtil() {
    }

    public static void showTaskReminder(Context context, String title, String content) {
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
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);
        builder.setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(title)
                .setContentText(content)
                .setAutoCancel(true);
        manager.notify(NOTIFICATION_ID, builder.build());
    }
}
