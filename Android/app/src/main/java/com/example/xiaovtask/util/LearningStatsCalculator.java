package com.example.xiaovtask.util;

import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.FocusSession;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.MineLearningStats;

import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Pure calculation of task and focus statistics; no IO or Android UI dependency. */
public class LearningStatsCalculator {
    public MineLearningStats calculate(
            List<LearningActionCard> tasks,
            List<FocusSession> focusSessions,
            long now
    ) {
        int totalTasks = 0;
        int completedTasks = 0;
        int focusMinutes = 0;
        Set<Long> activeDays = new HashSet<>();

        for (LearningActionCard task : tasks) {
            if (!TaskStatus.CANCELED.equals(task.getStatus())) {
                totalTasks++;
            }
            if (TaskStatus.DONE.equals(task.getStatus())) {
                completedTasks++;
                if (task.getCompletedAt() != null) {
                    activeDays.add(toDayStart(task.getCompletedAt()));
                }
            }
        }
        for (FocusSession session : focusSessions) {
            focusMinutes += Math.max(0, session.getActualMinutes());
            if (session.getActualMinutes() > 0 && session.getEndTime() != null) {
                activeDays.add(toDayStart(session.getEndTime()));
            }
        }

        int completionRate = totalTasks == 0 ? 0 : completedTasks * 100 / totalTasks;
        return new MineLearningStats(
                totalTasks,
                completedTasks,
                completionRate,
                focusMinutes,
                calculateStreak(activeDays, now)
        );
    }

    private int calculateStreak(Set<Long> activeDays, long now) {
        Calendar cursor = Calendar.getInstance();
        cursor.setTimeInMillis(now);
        normalizeToDayStart(cursor);
        if (!activeDays.contains(cursor.getTimeInMillis())) {
            cursor.add(Calendar.DAY_OF_YEAR, -1);
        }
        int streak = 0;
        while (activeDays.contains(cursor.getTimeInMillis())) {
            streak++;
            cursor.add(Calendar.DAY_OF_YEAR, -1);
        }
        return streak;
    }

    private long toDayStart(long timestamp) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(timestamp);
        normalizeToDayStart(calendar);
        return calendar.getTimeInMillis();
    }

    private void normalizeToDayStart(Calendar calendar) {
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
    }
}
