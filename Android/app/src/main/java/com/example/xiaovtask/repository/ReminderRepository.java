package com.example.xiaovtask.repository;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.Reminder;

import java.util.List;

public interface ReminderRepository {
    void getReminderById(long reminderId, AppCallback<Reminder> callback);

    void getPendingReminders(AppCallback<List<Reminder>> callback);

    void markReminderFired(long reminderId, AppCallback<Boolean> callback);
}
