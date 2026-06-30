package com.example.xiaovtask.service.reminder;

import com.example.xiaovtask.constant.ReminderStatus;
import com.example.xiaovtask.model.Reminder;

import java.util.ArrayList;
import java.util.List;

/** Selects persisted reminders that are still valid for AlarmManager restoration. */
public class ReminderRestorePolicy {
    public List<Reminder> selectFuturePending(List<Reminder> reminders, long nowMillis) {
        List<Reminder> restorable = new ArrayList<>();
        if (reminders == null) {
            return restorable;
        }
        for (Reminder reminder : reminders) {
            if (reminder != null
                    && ReminderStatus.PENDING.equals(reminder.getStatus())
                    && reminder.getRemindTime() > nowMillis) {
                restorable.add(reminder);
            }
        }
        return restorable;
    }
}
