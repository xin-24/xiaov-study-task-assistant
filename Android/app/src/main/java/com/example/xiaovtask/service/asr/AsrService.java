package com.example.xiaovtask.service.asr;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.NoticeSource;

public interface AsrService {
    void transcribe(String audioFileId, AppCallback<NoticeSource> callback);
}
