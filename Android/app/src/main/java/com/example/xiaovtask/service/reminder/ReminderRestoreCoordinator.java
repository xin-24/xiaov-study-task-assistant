package com.example.xiaovtask.service.reminder;

import android.util.Log;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.model.AvailabilityResult;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.model.ScheduleResult;
import com.example.xiaovtask.repository.ReminderRepository;
import com.example.xiaovtask.util.AppExecutors;

import java.util.List;

/** Rebuilds future AlarmManager entries from reminders persisted in SQLite. */
public class ReminderRestoreCoordinator {
    private final ReminderRepository reminderRepository;
    private final ReminderScheduler reminderScheduler;
    private final AppExecutors appExecutors;
    private final ReminderRestorePolicy restorePolicy;

    public ReminderRestoreCoordinator(
            ReminderRepository reminderRepository,
            ReminderScheduler reminderScheduler,
            AppExecutors appExecutors,
            ReminderRestorePolicy restorePolicy
    ) {
        this.reminderRepository = reminderRepository;
        this.reminderScheduler = reminderScheduler;
        this.appExecutors = appExecutors;
        this.restorePolicy = restorePolicy;
    }

    public void restoreFutureReminders(AppCallback<Integer> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        reminderRepository.getPendingReminders(result -> {
            if (result.getStatus() == AppResult.Status.LOADING) {
                return;
            }
            if (result.getStatus() == AppResult.Status.EMPTY) {
                notifySuccess(callback, 0);
                return;
            }
            if (result.getStatus() != AppResult.Status.SUCCESS || result.getData() == null) {
                notifyError(callback, result.getMessage(), result.getThrowable());
                return;
            }
            List<Reminder> reminders = restorePolicy.selectFuturePending(
                    result.getData(),
                    System.currentTimeMillis()
            );
            if (reminders.isEmpty()) {
                notifySuccess(callback, 0);
                return;
            }
            appExecutors.networkIO(() -> checkAvailability(reminders, callback));
        });
    }

    private void checkAvailability(List<Reminder> reminders, AppCallback<Integer> callback) {
        reminderScheduler.checkAvailability(result -> {
            if (result.getStatus() == AppResult.Status.ERROR) {
                notifyError(callback, result.getMessage(), result.getThrowable());
                return;
            }
            AvailabilityResult availability = result.getData();
            boolean available = result.getStatus() == AppResult.Status.SUCCESS
                    && availability != null
                    && availability.getStatus() == AvailabilityResult.Status.AVAILABLE;
            if (!available) {
                notifySuccess(callback, 0);
                return;
            }
            appExecutors.networkIO(() -> scheduleAtIndex(reminders, 0, 0, callback));
        });
    }

    private void scheduleAtIndex(
            List<Reminder> reminders,
            int index,
            int scheduledCount,
            AppCallback<Integer> callback
    ) {
        if (index >= reminders.size()) {
            notifySuccess(callback, scheduledCount);
            return;
        }
        Reminder reminder = reminders.get(index);
        reminderScheduler.scheduleReminder(reminder, result -> {
            ScheduleResult scheduleResult = result.getData();
            boolean scheduled = result.getStatus() == AppResult.Status.SUCCESS
                    && scheduleResult != null
                    && scheduleResult.isSuccess();
            if (!scheduled) {
                Log.w(AppConstants.TAG, "恢复提醒失败: " + reminder.getId());
            }
            int nextCount = scheduled ? scheduledCount + 1 : scheduledCount;
            appExecutors.networkIO(() -> scheduleAtIndex(
                    reminders,
                    index + 1,
                    nextCount,
                    callback
            ));
        });
    }

    private void notifySuccess(AppCallback<Integer> callback, int scheduledCount) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.success(scheduledCount)));
    }

    private void notifyError(AppCallback<Integer> callback, String message, Throwable throwable) {
        String resolvedMessage = message == null ? "恢复提醒失败" : message;
        appExecutors.mainThread(() -> callback.onResult(
                AppResult.error(resolvedMessage, throwable)
        ));
    }
}
