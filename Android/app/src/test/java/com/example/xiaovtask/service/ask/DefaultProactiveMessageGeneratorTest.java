package com.example.xiaovtask.service.ask;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.ProactivePrompt;
import com.example.xiaovtask.util.TaskPressureCalculator;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class DefaultProactiveMessageGeneratorTest {
    private final DefaultProactiveMessageGenerator generator =
            new DefaultProactiveMessageGenerator(new TaskPressureCalculator());

    @Test
    public void dueSoonTodoHasHighestPriority() {
        long now = System.currentTimeMillis();
        LearningActionCard dueSoon = createTask(
                1L, TaskStatus.TODO, now + hour(2), now, now
        );
        LearningActionCard stalled = createTask(
                2L, TaskStatus.TODO, now + hour(24), now - hour(72), now - hour(72)
        );

        AppResult<ProactivePrompt> result = generate(Arrays.asList(stalled, dueSoon));

        assertEquals(AppResult.Status.SUCCESS, result.getStatus());
        assertEquals(ProactivePrompt.TYPE_DUE_SOON, result.getData().getType());
        assertEquals(1L, result.getData().getRelatedTaskId().longValue());
    }

    @Test
    public void stalledNearDeadlineCreatesCarePrompt() {
        long now = System.currentTimeMillis();
        LearningActionCard stalled = createTask(
                1L, TaskStatus.TODO, now + hour(48), now - hour(72), now - hour(72)
        );

        AppResult<ProactivePrompt> result = generate(Arrays.asList(stalled));

        assertEquals(AppResult.Status.SUCCESS, result.getStatus());
        assertEquals(ProactivePrompt.TYPE_STALLED, result.getData().getType());
    }

    @Test
    public void overloadedScheduleCreatesHighLoadPrompt() {
        long now = System.currentTimeMillis();
        List<LearningActionCard> tasks = Arrays.asList(
                createTask(1L, TaskStatus.TODO, now + hour(24), now, now),
                createTask(2L, TaskStatus.TODO, now + hour(25), now, now),
                createTask(3L, TaskStatus.TODO, now + hour(26), now, now),
                createTask(4L, TaskStatus.TODO, now + hour(96), now, now),
                createTask(5L, TaskStatus.TODO, now + hour(97), now, now),
                createTask(6L, TaskStatus.DOING, now + hour(98), now, now)
        );

        AppResult<ProactivePrompt> result = generate(tasks);

        assertEquals(AppResult.Status.SUCCESS, result.getStatus());
        assertEquals(ProactivePrompt.TYPE_HIGH_LOAD, result.getData().getType());
        assertEquals(3, result.getData().getRelatedCount());
    }

    @Test
    public void twoCompletedTodayCreatesEncouragement() {
        long now = System.currentTimeMillis();
        AppResult<ProactivePrompt> result = generate(Arrays.asList(
                createTask(1L, TaskStatus.DONE, now - hour(1), now - hour(2), now),
                createTask(2L, TaskStatus.DONE, now - hour(1), now - hour(2), now)
        ));

        assertEquals(AppResult.Status.SUCCESS, result.getStatus());
        assertEquals(ProactivePrompt.TYPE_COMPLETION, result.getData().getType());
    }

    @Test
    public void ordinaryTaskProducesNoPrompt() {
        long now = System.currentTimeMillis();
        AppResult<ProactivePrompt> result = generate(Arrays.asList(
                createTask(1L, TaskStatus.TODO, now + hour(120), now, now)
        ));

        assertEquals(AppResult.Status.EMPTY, result.getStatus());
        assertNotNull(result);
        assertTrue(result.getData() == null);
    }

    private AppResult<ProactivePrompt> generate(List<LearningActionCard> tasks) {
        @SuppressWarnings("unchecked")
        AppResult<ProactivePrompt>[] resultHolder = new AppResult[1];
        generator.generatePrompt(tasks, result -> resultHolder[0] = result);
        return resultHolder[0];
    }

    private LearningActionCard createTask(
            long id,
            String status,
            long deadline,
            long createdAt,
            long updatedAt
    ) {
        return new LearningActionCard(
                id, "任务" + id, "课程", deadline, deadline, status,
                "", "", "", "", "", "", "", "normal",
                createdAt, updatedAt, null, null, null, null
        );
    }

    private long hour(int hours) {
        return hours * 60L * 60L * 1000L;
    }
}
