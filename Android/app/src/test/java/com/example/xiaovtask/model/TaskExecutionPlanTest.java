package com.example.xiaovtask.model;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;

public class TaskExecutionPlanTest {
    @Test
    public void calculatesEndAndReminderFromAbsoluteStart() {
        long start = 2_000_000L;
        TaskExecutionPlan plan = new TaskExecutionPlan(
                Arrays.asList("整理公式", "完成习题"),
                start,
                25,
                10
        );

        assertEquals(start + 25L * 60L * 1000L, plan.getPlannedEndTime());
        assertEquals(start - 10L * 60L * 1000L, plan.getReminderTime());
    }
}
