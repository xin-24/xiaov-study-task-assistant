package com.example.xiaovtask.util;

import android.util.Log;

import com.example.xiaovtask.constant.AppConstants;

public final class LogUtil {
    private LogUtil() {
    }

    public static void d(String message) {
        Log.d(AppConstants.TAG, message);
    }

    public static void e(String message, Throwable throwable) {
        Log.e(AppConstants.TAG, message, throwable);
    }
}
