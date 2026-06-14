package com.example.xiaovtask.util;

import android.content.Context;

public final class PermissionUtil {
    private PermissionUtil() {
    }

    public static boolean hasPostNotificationPermission(Context context) {
        return android.os.Build.VERSION.SDK_INT < 33
                || context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
}
