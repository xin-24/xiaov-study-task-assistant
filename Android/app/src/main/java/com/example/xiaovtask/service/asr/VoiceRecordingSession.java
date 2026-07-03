package com.example.xiaovtask.service.asr;

import android.net.Uri;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;

/** Coordinates one screen's start, stop, cancel, and late recorder callbacks. */
public class VoiceRecordingSession {
    private final VoiceRecorder voiceRecorder;
    private AppCallback<Uri> activeCallback;
    private boolean active;
    private boolean recording;
    private boolean stopping;
    private long sessionGeneration;

    public VoiceRecordingSession(VoiceRecorder voiceRecorder) {
        this.voiceRecorder = voiceRecorder;
    }

    public void start(AppCallback<Uri> callback) {
        if (active) {
            return;
        }
        active = true;
        recording = false;
        stopping = false;
        activeCallback = callback;
        long activeGeneration = ++sessionGeneration;
        voiceRecorder.startRecording(result -> handleRecordingResult(activeGeneration, result));
    }

    public void stop() {
        if (!active || stopping) {
            return;
        }
        stopping = true;
        notifyActiveCallback(AppResult.loading());
        long stoppingGeneration = sessionGeneration;
        voiceRecorder.stopRecording(result -> {
            if (stoppingGeneration != sessionGeneration) {
                return;
            }
            if (result.getStatus() == AppResult.Status.ERROR) {
                stopping = false;
                notifyActiveCallback(AppResult.error(result.getMessage(), result.getThrowable()));
            }
        });
    }

    public void cancel() {
        if (!active) {
            return;
        }
        sessionGeneration++;
        active = false;
        recording = false;
        stopping = false;
        activeCallback = null;
        voiceRecorder.cancelRecording(result -> {
            // Screen teardown deliberately ignores cancellation completion.
        });
    }

    public boolean isRecording() {
        return recording;
    }

    private void handleRecordingResult(long resultGeneration, AppResult<Uri> result) {
        if (resultGeneration != sessionGeneration) {
            return;
        }
        if (result.getStatus() == AppResult.Status.STREAMING) {
            recording = true;
            if (!stopping) {
                notifyActiveCallback(result);
            }
            return;
        }
        if (result.getStatus() == AppResult.Status.LOADING) {
            notifyActiveCallback(result);
            return;
        }
        active = false;
        recording = false;
        stopping = false;
        notifyActiveCallback(result);
        activeCallback = null;
    }

    private void notifyActiveCallback(AppResult<Uri> result) {
        AppCallback<Uri> callback = activeCallback;
        if (callback != null) {
            callback.onResult(result);
        }
    }
}
