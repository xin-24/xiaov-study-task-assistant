package com.example.xiaovtask.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TaskFieldUpdatePolicyTest {
    @Test
    public void deadlineChangeKeepsOriginalReminderOffset() {
        long hour = 60L * 60L * 1000L;
        long oldDeadline = 10L * hour;
        long oldReminder = 8L * hour;
        long newDeadline = 20L * hour;

        assertEquals(18L * hour, TaskFieldUpdatePolicy.shiftReminderTime(
                oldDeadline, oldReminder, newDeadline
        ));
    }

    @Test
    public void durationCannotBeLessThanCommittedWork() {
        assertTrue(TaskFieldUpdatePolicy.isDurationValid(90, 60));
        assertFalse(TaskFieldUpdatePolicy.isDurationValid(50, 60));
        assertFalse(TaskFieldUpdatePolicy.isDurationValid(601, 60));
    }

    @Test
    public void latestStartUsesRemainingWorkAfterActualFocus() {
        long minute = 60_000L;
        assertEquals(940L * minute, TaskFieldUpdatePolicy.calculateLatestStart(
                1_000L * minute, 90, 30, 100L * minute
        ));
    }
}
