package com.example.xiaovtask.service.reminder;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.AvailabilityResult;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.model.ScheduleResult;
import com.example.xiaovtask.util.AppExecutors;

import java.util.List;

public class MockReminderScheduler implements ReminderScheduler {
    private final AppExecutors appExecutors;

    public MockReminderScheduler(AppExecutors appExecutors) {
        this.appExecutors = appExecutors;
    }

    @Override
    public void checkAvailability(AppCallback<AvailabilityResult> callback) {
        appExecutors.networkIO(() -> appExecutors.mainThread(() -> callback.onResult(
                AppResult.success(AvailabilityResult.available())
        )));
    }

    @Override
    public void scheduleReminder(Reminder reminder, AppCallback<ScheduleResult> callback) {
        appExecutors.networkIO(() -> appExecutors.mainThread(() -> callback.onResult(
                AppResult.success(new ScheduleResult(true, null, null, "Mock提醒已设置"))
        )));
    }

    @Override
    public void cancelReminder(long reminderId, AppCallback<Boolean> callback) {
        appExecutors.networkIO(() -> appExecutors.mainThread(() -> callback.onResult(AppResult.success(true))));
    }

    @Override
    public void cancelReminders(List<Reminder> reminders, AppCallback<Boolean> callback) {
        appExecutors.networkIO(() -> appExecutors.mainThread(() -> callback.onResult(AppResult.success(true))));
    }
}
