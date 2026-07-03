package com.example.xiaovtask.service.ask;

import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.constant.ReminderStatus;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.model.SubTask;
import com.example.xiaovtask.model.TaskAction;

import java.util.List;

/** 将已校验的聊天 FC 参数确定性转成本地学习行动卡。 */
public final class ChatTaskCardFactory {
    private static final long MINUTE_MILLIS = 60L * 1000L;

    private ChatTaskCardFactory() {
    }

    public static LearningActionCard create(TaskAction action, long now) {
        if (!isValid(action, now)) {
            return null;
        }
        long latestStart = Math.max(
                now,
                action.getDeadline() - action.getEstimatedDurationMinutes() * MINUTE_MILLIS
        );
        LearningActionCard card = new LearningActionCard(
                0L,
                action.getTargetTask().trim(),
                normalize(action.getCourse()),
                latestStart,
                action.getDeadline(),
                TaskStatus.TODO,
                AppConstants.SOURCE_CHAT_FC,
                "",
                "",
                "",
                "",
                "",
                "",
                "normal",
                now,
                now,
                action.getEstimatedDurationMinutes(),
                null,
                null,
                null
        );
        addSubtasks(card, action);
        addReminders(card, action, now);
        return card;
    }

    private static boolean isValid(TaskAction action, long now) {
        if (action == null
                || action.getTargetTask() == null
                || action.getTargetTask().trim().isEmpty()
                || action.getTargetTask().trim().length() > 50
                || action.getSubtasks().isEmpty()
                || action.getSubtasks().size() > 6
                || !hasUsableSubtask(action.getSubtasks())) {
            return false;
        }
        int duration = action.getEstimatedDurationMinutes();
        int reminderMinutes = action.getReminderBeforeMinutes();
        long reminderTime = action.getDeadline() - reminderMinutes * MINUTE_MILLIS;
        return duration >= 10
                && duration <= 600
                && reminderMinutes >= 0
                && reminderMinutes <= 10_080
                && action.getDeadline() > now
                && reminderTime > now;
    }

    private static boolean hasUsableSubtask(List<String> subtasks) {
        for (String title : subtasks) {
            if (title != null && !title.trim().isEmpty() && title.trim().length() <= 40) {
                return true;
            }
        }
        return false;
    }

    private static void addSubtasks(LearningActionCard card, TaskAction action) {
        int sortOrder = 0;
        for (String title : action.getSubtasks()) {
            String normalizedTitle = normalize(title);
            if (normalizedTitle.isEmpty()) {
                continue;
            }
            card.getSubtasks().add(new SubTask(
                    0L,
                    0L,
                    normalizedTitle,
                    TaskStatus.TODO,
                    sortOrder++
            ));
        }
    }

    private static void addReminders(LearningActionCard card, TaskAction action, long now) {
        if (action.getReminderBeforeMinutes() > 0) {
            long reminderTime = action.getDeadline()
                    - action.getReminderBeforeMinutes() * MINUTE_MILLIS;
            if (reminderTime > now) {
                card.getReminders().add(buildReminder(
                        card.getTitle(),
                        reminderTime,
                        "BEFORE_" + action.getReminderBeforeMinutes() + "_MINUTES"
                ));
            }
        }
        card.getReminders().add(buildReminder(
                card.getTitle(),
                action.getDeadline(),
                "AT_DEADLINE"
        ));
    }

    private static Reminder buildReminder(String title, long reminderTime, String reminderType) {
        Reminder reminder = new Reminder();
        reminder.setTitle(title);
        reminder.setRemindTime(reminderTime);
        reminder.setRemindType(reminderType);
        reminder.setStatus(ReminderStatus.PENDING);
        return reminder;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim();
    }
}
