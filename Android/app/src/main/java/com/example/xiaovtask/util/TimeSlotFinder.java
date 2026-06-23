package com.example.xiaovtask.util;

import com.example.xiaovtask.model.TimeSlot;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** 在每天 08:00–22:30 的可规划时段内查找空闲执行时间。 */
public class TimeSlotFinder {
    private static final int DAY_START_HOUR = 8;
    private static final int DAY_END_HOUR = 22;
    private static final int DAY_END_MINUTE = 30;
    private static final long MINUTE_MILLIS = 60L * 1000L;

    public List<TimeSlot> findAvailableSlots(
            int durationMinutes,
            long deadlineMillis,
            List<TimeSlot> occupiedSlots,
            long now,
            int maxResults
    ) {
        if (durationMinutes <= 0 || deadlineMillis <= now || maxResults <= 0) {
            return Collections.emptyList();
        }
        long durationMillis = durationMinutes * MINUTE_MILLIS;
        List<TimeSlot> sortedOccupied = new ArrayList<>(occupiedSlots);
        Collections.sort(sortedOccupied, Comparator.comparingLong(TimeSlot::getStartMillis));
        List<TimeSlot> result = new ArrayList<>();

        Calendar day = Calendar.getInstance();
        day.setTimeInMillis(now);
        resetToStartOfDay(day);
        while (day.getTimeInMillis() < deadlineMillis && result.size() < maxResults) {
            long dayStart = getTimeForDay(day, DAY_START_HOUR, 0);
            long dayEnd = Math.min(getTimeForDay(day, DAY_END_HOUR, DAY_END_MINUTE), deadlineMillis);
            long candidateStart = roundUpToHalfHour(Math.max(now, dayStart));
            addDaySlots(result, sortedOccupied, candidateStart, dayEnd, durationMillis, maxResults);
            day.add(Calendar.DAY_OF_YEAR, 1);
        }
        return result;
    }

    private void addDaySlots(
            List<TimeSlot> result,
            List<TimeSlot> occupiedSlots,
            long dayStart,
            long dayEnd,
            long durationMillis,
            int maxResults
    ) {
        long candidateStart = dayStart;
        for (TimeSlot occupiedSlot : occupiedSlots) {
            if (occupiedSlot.getEndMillis() <= candidateStart || occupiedSlot.getStartMillis() >= dayEnd) {
                continue;
            }
            if (candidateStart + durationMillis <= occupiedSlot.getStartMillis()) {
                result.add(new TimeSlot(candidateStart, candidateStart + durationMillis));
                if (result.size() >= maxResults) {
                    return;
                }
            }
            candidateStart = Math.max(candidateStart, occupiedSlot.getEndMillis());
            if (candidateStart >= dayEnd) {
                return;
            }
        }
        if (candidateStart + durationMillis <= dayEnd && result.size() < maxResults) {
            result.add(new TimeSlot(candidateStart, candidateStart + durationMillis));
        }
    }

    private long roundUpToHalfHour(long timeMillis) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(timeMillis);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        int minute = calendar.get(Calendar.MINUTE);
        if (minute == 0 || minute == 30) {
            return calendar.getTimeInMillis();
        }
        calendar.add(Calendar.MINUTE, minute < 30 ? 30 - minute : 60 - minute);
        return calendar.getTimeInMillis();
    }

    private void resetToStartOfDay(Calendar calendar) {
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
    }

    private long getTimeForDay(Calendar day, int hour, int minute) {
        Calendar copy = (Calendar) day.clone();
        copy.set(Calendar.HOUR_OF_DAY, hour);
        copy.set(Calendar.MINUTE, minute);
        return copy.getTimeInMillis();
    }
}
