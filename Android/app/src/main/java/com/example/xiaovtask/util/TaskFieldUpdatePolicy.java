package com.example.xiaovtask.util;

/** 任务字段修改使用的无IO确定性校验与时间计算。 */
public final class TaskFieldUpdatePolicy {
    private static final long MINUTE_MILLIS = 60_000L;

    private TaskFieldUpdatePolicy() {
    }

    public static boolean isDurationValid(int durationMinutes, int committedMinutes) {
        return durationMinutes >= 10
                && durationMinutes <= 600
                && durationMinutes >= committedMinutes;
    }

    public static long calculateLatestStart(
            long deadline,
            int estimatedMinutes,
            int actualMinutes,
            long now
    ) {
        int remainingMinutes = Math.max(estimatedMinutes - actualMinutes, 0);
        return Math.max(now, deadline - remainingMinutes * MINUTE_MILLIS);
    }

    public static long shiftReminderTime(
            long oldDeadline,
            long oldReminderTime,
            long newDeadline
    ) {
        long offset = Math.max(oldDeadline - oldReminderTime, 0L);
        return newDeadline - offset;
    }
}
