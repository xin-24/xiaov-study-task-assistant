package com.example.xiaovtask.service.asr;

import android.net.Uri;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.AvailabilityResult;

/** Captures microphone audio for the existing remote ASR recognition flow. */
public interface VoiceRecorder {
    void checkAvailability(AppCallback<AvailabilityResult> callback);

    /** Emits STREAMING after capture starts and SUCCESS with a WAV Uri when capture finishes. */
    void startRecording(AppCallback<Uri> callback);

    void stopRecording(AppCallback<Boolean> callback);

    void cancelRecording(AppCallback<Boolean> callback);
}
