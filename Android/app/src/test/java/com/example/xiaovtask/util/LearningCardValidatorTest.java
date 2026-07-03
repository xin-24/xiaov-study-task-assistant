package com.example.xiaovtask.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.Reminder;

import org.junit.Test;

public class LearningCardValidatorTest {
    private static final long NOW = 1_000_000L;

    @Test
    public void acceptsFutureWellFormedCard() {
        assertTrue(LearningCardValidator.isValidForCreate(
                card("完成实验报告", NOW + 3_600_000L, null, null), NOW
        ));
    }

    @Test
    public void rejectsBlankTitleAndPastDeadline() {
        LearningActionCard blank = card("   ", NOW + 3_600_000L, null, null);
        assertFalse(LearningCardValidator.isValidForCreate(blank, NOW));
        assertFalse(LearningCardValidator.isValidForCreate(
                card("完成实验报告", NOW, null, null), NOW
        ));
    }

    @Test
    public void rejectsPastReminderAndInvalidPlanWindow() {
        LearningActionCard reminderCard = card(
                "完成实验报告", NOW + 3_600_000L, null, null
        );
        Reminder reminder = new Reminder();
        reminder.setRemindTime(NOW - 1L);
        reminderCard.getReminders().add(reminder);
        assertFalse(LearningCardValidator.isValidForCreate(reminderCard, NOW));

        LearningActionCard planCard = card(
                "完成实验报告",
                NOW + 3_600_000L,
                NOW + 3_000_000L,
                NOW + 4_000_000L
        );
        assertFalse(LearningCardValidator.isValidForCreate(planCard, NOW));
    }

    @Test
    public void validatesReminderMinuteRange() {
        assertTrue(LearningCardValidator.isValidReminderMinutes(0));
        assertTrue(LearningCardValidator.isValidReminderMinutes(10_080));
        assertFalse(LearningCardValidator.isValidReminderMinutes(-1));
        assertFalse(LearningCardValidator.isValidReminderMinutes(10_081));
    }

    private LearningActionCard card(
            String title,
            long deadline,
            Long plannedStart,
            Long plannedEnd
    ) {
        return new LearningActionCard(
                0L, title, "实验课", deadline - 60_000L, deadline,
                TaskStatus.TODO, "测试", "", "", "", "", "", "", "normal",
                NOW, NOW, 60, plannedStart, plannedEnd, null
        );
    }
}
