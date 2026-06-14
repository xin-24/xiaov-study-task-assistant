package com.example.xiaovtask.service.ai;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.NoticeSource;
import com.example.xiaovtask.model.RecognitionResult;

public interface NoticeAnalyzer {
    void analyze(NoticeSource source, AppCallback<RecognitionResult> callback);
}
