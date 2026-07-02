package com.example.xiaovtask.service.asr;

import android.net.Uri;

import com.example.xiaovtask.common.AppCallback;

/** Converts a completed audio recording into text without applying task extraction. */
public interface AsrService {
    void transcribe(Uri audioUri, AppCallback<String> callback);
}
