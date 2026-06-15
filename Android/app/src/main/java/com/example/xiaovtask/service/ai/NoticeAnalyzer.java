package com.example.xiaovtask.service.ai;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.RecognitionResult;

public interface NoticeAnalyzer {
    void analyzeNotice(String rawText, AppCallback<RecognitionResult> callback);
}
