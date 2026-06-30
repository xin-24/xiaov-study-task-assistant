package com.example.xiaovtask.service.reminder;

import static org.junit.Assert.assertEquals;

import com.example.xiaovtask.constant.ReminderStatus;
import com.example.xiaovtask.model.Reminder;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class ReminderRestorePolicyTest {
    private final ReminderRestorePolicy policy = new ReminderRestorePolicy();

    @Test
    public void selectFuturePending_onlyReturnsValidFutureReminders() {
        long now = 1_000L;
        Reminder futurePending = reminder(1L, ReminderStatus.PENDING, 2_000L);
        Reminder pastPending = reminder(2L, ReminderStatus.PENDING, 900L);
        Reminder fired = reminder(3L, ReminderStatus.FIRED, 3_000L);
        Reminder canceled = reminder(4L, ReminderStatus.CANCELED, 4_000L);

        List<Reminder> result = policy.selectFuturePending(
                Arrays.asList(pastPending, futurePending, fired, canceled, null),
                now
        );

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getId());
    }

    @Test
    public void selectFuturePending_treatsCurrentTimeAsExpired() {
        Reminder atCurrentTime = reminder(5L, ReminderStatus.PENDING, 1_000L);

        List<Reminder> result = policy.selectFuturePending(
                Arrays.asList(atCurrentTime),
                1_000L
        );

        assertEquals(0, result.size());
    }

    @Test
    public void selectFuturePending_handlesNullCollection() {
        assertEquals(0, policy.selectFuturePending(null, 1_000L).size());
    }

    private Reminder reminder(long id, String status, long remindTime) {
        Reminder reminder = new Reminder();
        reminder.setId(id);
        reminder.setStatus(status);
        reminder.setRemindTime(remindTime);
        return reminder;
    }
}
