package com.example.xiaovtask.service.asr;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.data.mock.MockNoticeData;
import com.example.xiaovtask.model.NoticeSource;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.LogUtil;

public class MockAsrService implements AsrService {
    private final AppExecutors appExecutors;

    public MockAsrService(AppExecutors appExecutors) {
        this.appExecutors = appExecutors;
    }

    @Override
    public void transcribe(String audioFileId, AppCallback<NoticeSource> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.networkIO(() -> {
            try {
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.success(MockNoticeData.sampleSource())
                ));
            } catch (Exception exception) {
                LogUtil.e("Mock ASR failed", exception);
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("样例语音转写失败", exception)
                ));
            }
        });
    }
}
