package com.example.xiaovtask.repository;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.Reminder;

public interface ReminderRepository {
    void getReminderById(long reminderId, AppCallback<Reminder> callback);
}
