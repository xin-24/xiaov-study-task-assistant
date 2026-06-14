package com.example.xiaovtask.service.ocr;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.NoticeSource;

public interface OcrService {
    void recognize(String imageFileId, AppCallback<NoticeSource> callback);
}
