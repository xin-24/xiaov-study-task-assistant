package com.example.xiaovtask.ui;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** Converts one continuous press gesture into start, release-to-recognize, or slide-up-to-cancel callbacks. */
public final class HoldToTalkTouchController implements View.OnTouchListener {
    private static final long DURATION_TICK_MILLIS = 1_000L;

    public interface Listener {
        boolean onHoldStartRequested();

        void onCancelStateChanged(boolean cancelPending);

        void onDurationChanged(int elapsedSeconds);

        void onHoldReleased(boolean cancelled);
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final float cancelDistancePixels;
    private final Listener listener;
    private final Runnable durationTicker = this::publishDuration;
    private View activeView;
    private float downRawY;
    private long startedAtMillis;
    private boolean tracking;
    private boolean cancelPending;

    public HoldToTalkTouchController(float cancelDistancePixels, Listener listener) {
        this.cancelDistancePixels = cancelDistancePixels;
        this.listener = listener;
    }

    @Override
    public boolean onTouch(View view, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                return beginGesture(view, event.getRawY());
            case MotionEvent.ACTION_MOVE:
                updateCancelState(event.getRawY());
                return true;
            case MotionEvent.ACTION_UP:
                finishGesture(view, cancelPending);
                return true;
            case MotionEvent.ACTION_CANCEL:
                finishGesture(view, true);
                return true;
            default:
                return tracking;
        }
    }

    public boolean isTracking() {
        return tracking;
    }

    public void reset() {
        mainHandler.removeCallbacks(durationTicker);
        if (activeView != null) {
            activeView.setPressed(false);
            if (activeView.getParent() != null) {
                activeView.getParent().requestDisallowInterceptTouchEvent(false);
            }
        }
        activeView = null;
        tracking = false;
        cancelPending = false;
    }

    private boolean beginGesture(View view, float rawY) {
        if (tracking || !listener.onHoldStartRequested()) {
            return true;
        }
        tracking = true;
        cancelPending = false;
        activeView = view;
        downRawY = rawY;
        startedAtMillis = SystemClock.elapsedRealtime();
        view.setPressed(true);
        if (view.getParent() != null) {
            view.getParent().requestDisallowInterceptTouchEvent(true);
        }
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        listener.onCancelStateChanged(false);
        publishDuration();
        return true;
    }

    private void updateCancelState(float rawY) {
        if (!tracking) {
            return;
        }
        boolean shouldCancel = downRawY - rawY >= cancelDistancePixels;
        if (shouldCancel == cancelPending) {
            return;
        }
        cancelPending = shouldCancel;
        listener.onCancelStateChanged(cancelPending);
        listener.onDurationChanged(currentElapsedSeconds());
    }

    private void finishGesture(View view, boolean cancelled) {
        if (!tracking) {
            return;
        }
        reset();
        view.performClick();
        listener.onHoldReleased(cancelled);
    }

    private void publishDuration() {
        if (!tracking) {
            return;
        }
        listener.onDurationChanged(currentElapsedSeconds());
        mainHandler.postDelayed(durationTicker, DURATION_TICK_MILLIS);
    }

    private int currentElapsedSeconds() {
        long elapsedMillis = SystemClock.elapsedRealtime() - startedAtMillis;
        return (int) (elapsedMillis / 1_000L);
    }
}
