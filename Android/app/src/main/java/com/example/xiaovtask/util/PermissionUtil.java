package com.example.xiaovtask.util;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

public final class PermissionUtil {
    private PermissionUtil() {
    }

    public static boolean hasPostNotificationPermission(Context context) {
        return Build.VERSION.SDK_INT < 33
                || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean areAppNotificationsEnabled(Context context) {
        NotificationManager manager = (NotificationManager) context.getSystemService(
                Context.NOTIFICATION_SERVICE
        );
        return manager != null && manager.areNotificationsEnabled();
    }

    public static boolean canShowNotifications(Context context) {
        return hasPostNotificationPermission(context) && areAppNotificationsEnabled(context);
    }

    public static boolean canScheduleExactAlarms(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || alarmManager == null
                || alarmManager.canScheduleExactAlarms();
    }
}
