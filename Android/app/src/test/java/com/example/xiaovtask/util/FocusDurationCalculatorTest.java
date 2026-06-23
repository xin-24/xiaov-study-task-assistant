package com.example.xiaovtask.util;

import static org.junit.Assert.assertEquals;

import com.example.xiaovtask.constant.FocusSessionStatus;
import com.example.xiaovtask.model.FocusSession;

import org.junit.Test;

public class FocusDurationCalculatorTest {
    private static final long MINUTE = 60_000L;
    private final FocusDurationCalculator calculator = new FocusDurationCalculator();

    @Test
    public void calculatesActualMinutesAfterRecordedPauses() {
        FocusSession session = new FocusSession(
                1L, 2L, 0L, null, 25, 0,
                FocusSessionStatus.RUNNING, null, 2L * MINUTE
        );

        assertEquals(2L * MINUTE, calculator.calculatePausedDuration(session, 32L * MINUTE));
        assertEquals(30, calculator.calculateActualMinutes(session, 32L * MINUTE, 2L * MINUTE));
    }

    @Test
    public void includesCurrentPauseWhenSessionEndsPaused() {
        FocusSession session = new FocusSession(
                1L, 2L, 0L, null, 25, 0,
                FocusSessionStatus.PAUSED, 20L * MINUTE, MINUTE
        );

        long pausedDuration = calculator.calculatePausedDuration(session, 26L * MINUTE);
        assertEquals(7L * MINUTE, pausedDuration);
        assertEquals(19, calculator.calculateActualMinutes(session, 26L * MINUTE, pausedDuration));
    }
}
