package com.example.xiaovtask.ui.home;

import static org.junit.Assert.assertEquals;

import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;

import org.junit.Test;

import java.util.Arrays;

public class HomeDashboardStateTest {
    @Test
    public void doneAndEndedStatsUseSeparateBuckets() {
        long now = System.currentTimeMillis();
        LearningActionCard doneTask = createTask(1L, TaskStatus.DONE, now - minute(10));
        LearningActionCard endedTask = createTask(2L, TaskStatus.ENDED, now - minute(20));
        LearningActionCard staleTodoTask = createTask(3L, TaskStatus.TODO, now - minute(30));
        LearningActionCard activeTask = createTask(4L, TaskStatus.TODO, now + minute(60));

        HomeDashboardState state = HomeDashboardState.fromTasks(Arrays.asList(
                doneTask,
                endedTask,
                staleTodoTask,
                activeTask
        ));

        assertEquals(1, state.getTodoCount());
        assertEquals(1, state.getDoneCount());
        assertEquals(2, state.getEndedCount());
        assertEquals(2, state.getOverdue().size());
    }

    private LearningActionCard createTask(long id, String status, long deadline) {
        return new LearningActionCard(
                id,
                "任务" + id,
                "课程",
                deadline,
                deadline,
                status,
                1_800_000_000_000L,
                1_800_000_000_000L
        );
    }

    private long minute(int minutes) {
        return minutes * 60L * 1000L;
    }
}
