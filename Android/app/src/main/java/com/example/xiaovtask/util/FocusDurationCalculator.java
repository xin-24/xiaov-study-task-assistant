package com.example.xiaovtask.util;

import com.example.xiaovtask.constant.FocusSessionStatus;
import com.example.xiaovtask.model.FocusSession;

/** 不依赖 Android 的专注时长计算，供会话结束与任务取消复用。 */
public class FocusDurationCalculator {
    private static final long MILLIS_PER_MINUTE = 60_000L;

    public long calculatePausedDuration(FocusSession session, long endTime) {
        long pausedDuration = session.getPausedDurationMillis();
        if (FocusSessionStatus.PAUSED.equals(session.getStatus())
                && session.getPauseStartedAt() != null) {
            pausedDuration += Math.max(0L, endTime - session.getPauseStartedAt());
        }
        return pausedDuration;
    }

    public int calculateActualMinutes(FocusSession session, long endTime, long pausedDuration) {
        long activeDuration = Math.max(0L, endTime - session.getStartTime() - pausedDuration);
        long actualMinutes = activeDuration / MILLIS_PER_MINUTE;
        return actualMinutes > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) actualMinutes;
    }
}
