package com.example.xiaovtask.service.ai;

import android.net.Uri;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.RecognitionResult;

public interface NoticeAnalyzer {
    void analyzeNotice(String rawText, AppCallback<RecognitionResult> callback);

    void analyzeNoticeImage(Uri imageUri, AppCallback<RecognitionResult> callback);

    /** 发送音频到后端进行ASR转写+任务识别 */
    void analyzeNoticeAudio(Uri audioUri, AppCallback<RecognitionResult> callback);
}
