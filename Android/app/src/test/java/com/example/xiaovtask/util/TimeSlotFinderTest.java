package com.example.xiaovtask.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.example.xiaovtask.model.TimeSlot;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.List;

public class TimeSlotFinderTest {
    @Test
    public void findsFirstFreeSlotAfterOccupiedTime() {
        long now = timeOfDay(9, 0);
        long deadline = timeOfDay(17, 0);
        long occupiedStart = timeOfDay(9, 0);
        long occupiedEnd = timeOfDay(10, 0);

        List<TimeSlot> slots = new TimeSlotFinder().findAvailableSlots(
                60,
                deadline,
                Arrays.asList(new TimeSlot(occupiedStart, occupiedEnd)),
                now,
                3
        );

        assertTrue(!slots.isEmpty());
        assertEquals(occupiedEnd, slots.get(0).getStartMillis());
        assertEquals(timeOfDay(11, 0), slots.get(0).getEndMillis());
    }

    @Test
    public void returnsEmptyWhenDeadlineIsBeforePlanningWindow() {
        long now = timeOfDay(7, 0);
        long deadline = timeOfDay(7, 30);

        List<TimeSlot> slots = new TimeSlotFinder().findAvailableSlots(
                30,
                deadline,
                Arrays.asList(),
                now,
                3
        );

        assertTrue(slots.isEmpty());
    }

    private long timeOfDay(int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, hour);
        calendar.set(Calendar.MINUTE, minute);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }
}
