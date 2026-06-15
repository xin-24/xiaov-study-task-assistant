package com.example.xiaovtask.repository;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.service.ai.NoticeAnalyzer;

public class NoticeRepository {
    private final NoticeAnalyzer noticeAnalyzer;

    public NoticeRepository(NoticeAnalyzer noticeAnalyzer) {
        this.noticeAnalyzer = noticeAnalyzer;
    }

    public void analyzeNotice(String rawText, AppCallback<RecognitionResult> callback) {
        noticeAnalyzer.analyzeNotice(rawText, callback);
    }
}
