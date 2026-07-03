package com.example.xiaovtask.util;

import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.Reminder;

/** 创建行动卡前的纯数据校验；UI与Repository可复用同一业务边界。 */
public final class LearningCardValidator {
    public static final int MAX_TITLE_LENGTH = 80;
    public static final int MAX_DURATION_MINUTES = 720;
    public static final int MAX_REMINDER_BEFORE_MINUTES = 10_080;

    private LearningCardValidator() {
    }

    public static boolean isValidForCreate(LearningActionCard card, long now) {
        if (card == null || !isValidTitle(card.getTitle()) || card.getDeadline() <= now) {
            return false;
        }
        Integer duration = card.getEstimatedDurationMinutes();
        if (duration == null || duration < 1 || duration > MAX_DURATION_MINUTES) {
            return false;
        }
        if (card.getPlannedStartTime() != null) {
            if (card.getPlannedEndTime() == null
                    || card.getPlannedStartTime() <= now
                    || card.getPlannedEndTime() <= card.getPlannedStartTime()
                    || card.getPlannedEndTime() > card.getDeadline()) {
                return false;
            }
        }
        for (Reminder reminder : card.getReminders()) {
            if (reminder == null || reminder.getRemindTime() <= now) {
                return false;
            }
        }
        return true;
    }

    public static boolean isValidTitle(String title) {
        String normalized = title == null ? "" : title.trim();
        return !normalized.isEmpty() && normalized.length() <= MAX_TITLE_LENGTH;
    }

    public static boolean isValidReminderMinutes(Integer minutes) {
        return minutes != null && minutes >= 0 && minutes <= MAX_REMINDER_BEFORE_MINUTES;
    }
}
