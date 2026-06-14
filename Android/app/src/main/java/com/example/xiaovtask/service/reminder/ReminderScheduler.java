package com.example.xiaovtask.service.reminder;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.AvailabilityResult;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.model.ScheduleResult;

import java.util.List;

public interface ReminderScheduler {
    void checkAvailability(AppCallback<AvailabilityResult> callback);

    void scheduleReminder(Reminder reminder, AppCallback<ScheduleResult> callback);

    void cancelReminder(long reminderId, AppCallback<Boolean> callback);

    void cancelReminders(List<Reminder> reminders, AppCallback<Boolean> callback);
}
