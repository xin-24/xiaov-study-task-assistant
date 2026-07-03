package com.example.xiaovtask.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.xiaovtask.model.StudyPlanItem;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class StudyPlanValidatorTest {
    @Test
    public void allowsSeparateBlocksForSameTaskWithinRemainingWork() {
        StudyPlanItem first = item(1L, 1_000L, 25);
        StudyPlanItem second = item(1L, 3_000_000L, 25);
        Map<Long, Integer> remaining = new HashMap<>();
        remaining.put(1L, 60);

        assertFalse(StudyPlanValidator.hasOverlap(Arrays.asList(first, second)));
        assertTrue(StudyPlanValidator.fitsRemainingWorkload(
                Arrays.asList(first, second), remaining
        ));
    }

    @Test
    public void rejectsOverlapAndOverAllocation() {
        StudyPlanItem first = item(1L, 1_000L, 25);
        StudyPlanItem overlapping = item(2L, 1_500_000L, 25);
        Map<Long, Integer> remaining = new HashMap<>();
        remaining.put(1L, 20);

        assertTrue(StudyPlanValidator.hasOverlap(Arrays.asList(first, overlapping)));
        assertFalse(StudyPlanValidator.fitsRemainingWorkload(
                Collections.singletonList(first), remaining
        ));
    }

    private StudyPlanItem item(long taskId, long start, int minutes) {
        return new StudyPlanItem(
                taskId, "任务" + taskId, Collections.singletonList("步骤"),
                start, minutes, 0, 10L
        );
    }
}
