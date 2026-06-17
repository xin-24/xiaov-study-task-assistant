package com.example.xiaovtask.service.ai;

import android.net.Uri;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.RecognitionResult;

public interface NoticeAnalyzer {
    void analyzeNotice(String rawText, AppCallback<RecognitionResult> callback);

    void analyzeNoticeImage(Uri imageUri, AppCallback<RecognitionResult> callback);
}
