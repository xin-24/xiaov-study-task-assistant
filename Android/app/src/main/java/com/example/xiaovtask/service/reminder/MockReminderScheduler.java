package com.example.xiaovtask.service.reminder;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.AvailabilityResult;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.model.ScheduleResult;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.LogUtil;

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
        appExecutors.networkIO(() -> {
            try {
                ScheduleResult result = new ScheduleResult(true, null, null, "Mock提醒已记录");
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
            } catch (Exception exception) {
                LogUtil.e("Mock schedule reminder failed", exception);
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("Mock提醒设置失败", exception)
                ));
            }
        });
    }

    @Override
    public void cancelReminder(long reminderId, AppCallback<Boolean> callback) {
        appExecutors.networkIO(() -> appExecutors.mainThread(() -> callback.onResult(
                AppResult.success(true)
        )));
    }

    @Override
    public void cancelReminders(List<Reminder> reminders, AppCallback<Boolean> callback) {
        appExecutors.networkIO(() -> appExecutors.mainThread(() -> callback.onResult(
                AppResult.success(true)
        )));
    }
}
