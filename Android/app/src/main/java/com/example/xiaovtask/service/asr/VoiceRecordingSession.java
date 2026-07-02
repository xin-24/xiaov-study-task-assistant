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
    private boolean discardResult;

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
        discardResult = false;
        activeCallback = callback;
        voiceRecorder.startRecording(this::handleRecordingResult);
    }

    public void stop() {
        if (!recording || stopping) {
            return;
        }
        stopping = true;
        notifyActiveCallback(AppResult.loading());
        voiceRecorder.stopRecording(result -> {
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
        discardResult = true;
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

    private void handleRecordingResult(AppResult<Uri> result) {
        if (discardResult) {
            return;
        }
        if (result.getStatus() == AppResult.Status.STREAMING) {
            recording = true;
            stopping = false;
            notifyActiveCallback(result);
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
