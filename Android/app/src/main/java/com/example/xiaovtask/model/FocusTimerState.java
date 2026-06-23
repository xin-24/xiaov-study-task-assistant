package com.example.xiaovtask.model;

/** 前台 UI 使用的短生命周期倒计时状态，不单独持久化。 */
public class FocusTimerState {
    private final FocusSession session;
    private final long remainingSeconds;
    private final boolean paused;

    public FocusTimerState(FocusSession session, long remainingSeconds, boolean paused) {
        this.session = session;
        this.remainingSeconds = remainingSeconds;
        this.paused = paused;
    }

    public FocusSession getSession() { return session; }
    public long getRemainingSeconds() { return remainingSeconds; }
    public boolean isPaused() { return paused; }
}
