package com.example.xiaovtask.service.ai;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.data.mock.MockNoticeData;
import com.example.xiaovtask.model.NoticeSource;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.LogUtil;

public class MockNoticeAnalyzer implements NoticeAnalyzer {
    private final AppExecutors appExecutors;

    public MockNoticeAnalyzer(AppExecutors appExecutors) {
        this.appExecutors = appExecutors;
    }

    @Override
    public void analyze(NoticeSource source, AppCallback<RecognitionResult> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.networkIO(() -> {
            try {
                RecognitionResult result = MockNoticeData.sampleRecognitionResult(source);
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
            } catch (Exception exception) {
                LogUtil.e("Mock notice analyze failed", exception);
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("样例通知识别失败", exception)
                ));
            }
        });
    }
}
