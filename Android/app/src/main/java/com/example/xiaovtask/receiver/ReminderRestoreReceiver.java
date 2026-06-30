package com.example.xiaovtask.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.di.ServiceLocator;

import java.util.concurrent.atomic.AtomicBoolean;

public class ReminderRestoreReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!isSupportedAction(intent.getAction())) {
            return;
        }
        PendingResult pendingResult = goAsync();
        AtomicBoolean finished = new AtomicBoolean(false);
        ServiceLocator.init(context.getApplicationContext());
        ServiceLocator.provideAppExecutors().networkIO(() ->
                ServiceLocator.provideReminderRestoreCoordinator()
                        .restoreFutureReminders(result -> {
                            if (result.getStatus() == AppResult.Status.LOADING) {
                                return;
                            }
                            if (result.getStatus() == AppResult.Status.ERROR) {
                                Log.e(AppConstants.TAG, "系统事件后恢复提醒失败", result.getThrowable());
                            }
                            finishOnce(pendingResult, finished);
                        })
        );
    }

    private boolean isSupportedAction(String action) {
        return Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                || AppConstants.ACTION_EXACT_ALARM_PERMISSION_CHANGED.equals(action);
    }

    private void finishOnce(PendingResult pendingResult, AtomicBoolean finished) {
        if (finished.compareAndSet(false, true)) {
            pendingResult.finish();
        }
    }
}
