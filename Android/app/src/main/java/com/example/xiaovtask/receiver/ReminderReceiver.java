package com.example.xiaovtask.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.constant.ReminderStatus;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.repository.ReminderRepository;
import com.example.xiaovtask.util.NotificationUtil;

import java.util.concurrent.atomic.AtomicBoolean;

public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        long reminderId = intent.getLongExtra(AppConstants.EXTRA_REMINDER_ID, -1L);
        if (reminderId == -1L) {
            return;
        }
        PendingResult pendingResult = goAsync();
        AtomicBoolean finished = new AtomicBoolean(false);
        Context appContext = context.getApplicationContext();
        ServiceLocator.init(appContext);
        ReminderRepository repository = ServiceLocator.provideReminderRepository();
        repository.getReminderById(reminderId, result -> {
            if (result.getStatus() == AppResult.Status.LOADING) {
                return;
            }
            if (result.getStatus() != AppResult.Status.SUCCESS || result.getData() == null) {
                finishOnce(pendingResult, finished);
                return;
            }
            Reminder reminder = result.getData();
            if (!ReminderStatus.PENDING.equals(reminder.getStatus())) {
                finishOnce(pendingResult, finished);
                return;
            }
            boolean shown = NotificationUtil.showTaskReminder(
                    appContext,
                    reminderId,
                    reminder.getTitle(),
                    reminder.getRemindType()
            );
            if (!shown) {
                Log.w(AppConstants.TAG, "提醒已触发但通知不可显示: " + reminderId);
            }
            repository.markReminderFired(reminderId, updateResult -> {
                if (updateResult.getStatus() == AppResult.Status.LOADING) {
                    return;
                }
                finishOnce(pendingResult, finished);
            });
        });
    }

    private void finishOnce(PendingResult pendingResult, AtomicBoolean finished) {
        if (finished.compareAndSet(false, true)) {
            pendingResult.finish();
        }
    }
}
