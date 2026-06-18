package com.example.xiaovtask.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.util.NotificationUtil;

public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        long reminderId = intent.getLongExtra(AppConstants.EXTRA_REMINDER_ID, -1L);
        if (reminderId == -1L) {
            return;
        }
        ServiceLocator.init(context.getApplicationContext());
        ServiceLocator.provideReminderRepository().getReminderById(reminderId, result -> {
            if (result.getStatus() != AppResult.Status.SUCCESS) {
                return;
            }
            Reminder reminder = result.getData();
            NotificationUtil.showTaskReminder(
                    context.getApplicationContext(),
                    reminderId,
                    reminder.getTitle(),
                    reminder.getRemindType()
            );
        });
    }
}
