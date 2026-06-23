package com.example.xiaovtask.service.focus;

import android.os.Handler;
import android.os.Looper;

import com.example.xiaovtask.constant.FocusSessionStatus;
import com.example.xiaovtask.model.FocusSession;
import com.example.xiaovtask.model.FocusTimerState;

/**
 * 仅负责前台倒计时渲染。会话的开始、暂停和结束均由 FocusRepository 持久化。
 */
public class FocusTimerManager {
    private static final long MILLIS_PER_SECOND = 1_000L;
    public static final int DEFAULT_FOCUS_MINUTES = 25;

    public interface Listener {
        void onTimerStateChanged(FocusTimerState state);

        void onTimerFinished(FocusSession session);
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private FocusSession activeSession;
    private Listener listener;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            dispatchTimerState();
        }
    };

    public void attach(FocusSession session, Listener timerListener) {
        handler.removeCallbacks(tickRunnable);
        activeSession = session;
        listener = timerListener;
        dispatchTimerState();
    }

    /** 页面销毁时停止 UI 刷新，但不改变数据库中的会话状态。 */
    public void detach() {
        handler.removeCallbacks(tickRunnable);
        listener = null;
    }

    public void clear() {
        handler.removeCallbacks(tickRunnable);
        activeSession = null;
        listener = null;
    }

    private void dispatchTimerState() {
        if (activeSession == null || listener == null) {
            return;
        }
        boolean paused = FocusSessionStatus.PAUSED.equals(activeSession.getStatus());
        long remainingSeconds = calculateRemainingSeconds(activeSession, System.currentTimeMillis());
        listener.onTimerStateChanged(new FocusTimerState(activeSession, remainingSeconds, paused));
        if (paused) {
            return;
        }
        if (remainingSeconds == 0L) {
            listener.onTimerFinished(activeSession);
            return;
        }
        handler.postDelayed(tickRunnable, MILLIS_PER_SECOND);
    }

    private long calculateRemainingSeconds(FocusSession session, long now) {
        long effectiveNow = now;
        if (FocusSessionStatus.PAUSED.equals(session.getStatus())
                && session.getPauseStartedAt() != null) {
            effectiveNow = session.getPauseStartedAt();
        }
        long activeMillis = Math.max(0L,
                effectiveNow - session.getStartTime() - session.getPausedDurationMillis());
        long plannedMillis = session.getPlannedMinutes() * 60_000L;
        long remainingMillis = Math.max(0L, plannedMillis - activeMillis);
        return (remainingMillis + MILLIS_PER_SECOND - 1L) / MILLIS_PER_SECOND;
    }
}
