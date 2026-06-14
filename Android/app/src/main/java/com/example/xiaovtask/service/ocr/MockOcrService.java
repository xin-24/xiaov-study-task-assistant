package com.example.xiaovtask.service.ocr;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.data.mock.MockNoticeData;
import com.example.xiaovtask.model.NoticeSource;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.LogUtil;

public class MockOcrService implements OcrService {
    private final AppExecutors appExecutors;

    public MockOcrService(AppExecutors appExecutors) {
        this.appExecutors = appExecutors;
    }

    @Override
    public void recognize(String imageFileId, AppCallback<NoticeSource> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.networkIO(() -> {
            try {
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.success(MockNoticeData.sampleSource())
                ));
            } catch (Exception exception) {
                LogUtil.e("Mock OCR failed", exception);
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("样例截图识别失败", exception)
                ));
            }
        });
    }
}
