package com.example.xiaovtask.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.TimeConflict;
import com.example.xiaovtask.model.TimeSlot;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class ConflictDetectorTest {
    @Test
    public void detectsOnlyRealOverlapWithActivePlannedTask() {
        LearningActionCard plannedTask = createTask(1L, TaskStatus.TODO, 10_000L, 20_000L);
        LearningActionCard canceledTask = createTask(2L, TaskStatus.CANCELED, 10_000L, 20_000L);

        List<TimeConflict> conflicts = new ConflictDetector().detectConflicts(
                new TimeSlot(15_000L, 25_000L),
                Arrays.asList(plannedTask, canceledTask)
        );

        assertEquals(1, conflicts.size());
        assertEquals(1L, conflicts.get(0).getConflictingTask().getId());
        assertEquals(15_000L, conflicts.get(0).getOverlapSlot().getStartMillis());
        assertEquals(20_000L, conflicts.get(0).getOverlapSlot().getEndMillis());
    }

    @Test
    public void ignoresTaskWithoutPersistedPlan() {
        LearningActionCard task = createTask(1L, TaskStatus.TODO, null, null);

        List<TimeConflict> conflicts = new ConflictDetector().detectConflicts(
                new TimeSlot(10_000L, 20_000L),
                Arrays.asList(task)
        );

        assertTrue(conflicts.isEmpty());
    }

    private LearningActionCard createTask(
            long id,
            String status,
            Long plannedStart,
            Long plannedEnd
    ) {
        return new LearningActionCard(
                id, "任务", "课程", 50_000L, 60_000L, status,
                "", "", "", "", "", "", "", "normal",
                0L, 0L, 60, plannedStart, plannedEnd, null
        );
    }
}
