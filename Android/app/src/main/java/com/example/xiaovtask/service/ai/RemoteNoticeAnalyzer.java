package com.example.xiaovtask.service.ai;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.NoticeSource;
import com.example.xiaovtask.model.RecognitionResult;

public class RemoteNoticeAnalyzer implements NoticeAnalyzer {
    @Override
    public void analyze(NoticeSource source, AppCallback<RecognitionResult> callback) {
        callback.onResult(AppResult.error("远程通知分析接口尚未接入", null));
    }
}
