package com.example.xiaovtask.util;

import static org.junit.Assert.assertEquals;

import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.FocusSession;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.MineLearningStats;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.TimeZone;

public class LearningStatsCalculatorTest {
    private TimeZone originalTimeZone;
    private LearningStatsCalculator calculator;

    @Before
    public void setUp() {
        originalTimeZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        calculator = new LearningStatsCalculator();
    }

    @After
    public void tearDown() {
        TimeZone.setDefault(originalTimeZone);
    }

    @Test
    public void calculate_combinesTasksFocusAndConsecutiveActiveDays() {
        long todayNoon = 1720094400000L; // 2024-07-04 12:00 UTC
        long todayMorning = 1720069200000L;
        long yesterdayMorning = 1719982800000L;
        LearningActionCard doneTask = task(1L, TaskStatus.DONE, yesterdayMorning);
        LearningActionCard todoTask = task(2L, TaskStatus.TODO, null);
        LearningActionCard canceledTask = task(3L, TaskStatus.CANCELED, null);
        FocusSession focusSession = focusSession(todayMorning, 75);

        MineLearningStats result = calculator.calculate(
                Arrays.asList(doneTask, todoTask, canceledTask),
                Collections.singletonList(focusSession),
                todayNoon
        );

        assertEquals(2, result.getTotalTasks());
        assertEquals(1, result.getCompletedTasks());
        assertEquals(50, result.getCompletionRate());
        assertEquals(75, result.getFocusMinutes());
        assertEquals(2, result.getStreakDays());
    }

    @Test
    public void calculate_withoutActivity_returnsZeroStats() {
        MineLearningStats result = calculator.calculate(
                Collections.emptyList(),
                Collections.emptyList(),
                1720094400000L
        );

        assertEquals(0, result.getTotalTasks());
        assertEquals(0, result.getCompletedTasks());
        assertEquals(0, result.getCompletionRate());
        assertEquals(0, result.getFocusMinutes());
        assertEquals(0, result.getStreakDays());
    }

    private LearningActionCard task(long id, String status, Long completedAt) {
        return new LearningActionCard(
                id,
                "Task " + id,
                "Course",
                0L,
                0L,
                status,
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "normal",
                0L,
                0L,
                null,
                null,
                null,
                null,
                completedAt
        );
    }

    private FocusSession focusSession(long endTime, int actualMinutes) {
        return new FocusSession(
                1L,
                1L,
                endTime - actualMinutes * 60_000L,
                endTime,
                actualMinutes,
                actualMinutes,
                "completed",
                null,
                0L
        );
    }
}
