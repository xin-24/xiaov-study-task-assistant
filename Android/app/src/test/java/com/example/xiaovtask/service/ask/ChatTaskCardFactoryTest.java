package com.example.xiaovtask.service.ask;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.TaskAction;

import org.junit.Test;

public class ChatTaskCardFactoryTest {
    @Test
    public void createsCardSubtasksAndReminder() {
        long now = 1_000_000L;
        TaskAction action = action(now + 3_600_000L, 30);

        LearningActionCard card = ChatTaskCardFactory.create(action, now);

        assertNotNull(card);
        assertEquals(2, card.getSubtasks().size());
        assertEquals(2, card.getReminders().size());
        assertEquals(now + 1_800_000L, card.getReminders().get(0).getRemindTime());
        assertEquals("AT_DEADLINE", card.getReminders().get(1).getRemindType());
        assertEquals(now + 3_600_000L, card.getReminders().get(1).getRemindTime());
    }

    @Test
    public void rejectsReminderThatWouldAlreadyBePast() {
        long now = 1_000_000L;
        TaskAction action = action(now + 20L * 60L * 1000L, 30);

        assertNull(ChatTaskCardFactory.create(action, now));
    }

    private TaskAction action(long deadline, int reminderMinutes) {
        TaskAction action = new TaskAction();
        action.setTargetTask("操作系统报告");
        action.setCourse("操作系统");
        action.setDeadline(deadline);
        action.setEstimatedDurationMinutes(120);
        action.setReminderBeforeMinutes(reminderMinutes);
        action.getSubtasks().add("查资料");
        action.getSubtasks().add("写初稿");
        return action;
    }
}
