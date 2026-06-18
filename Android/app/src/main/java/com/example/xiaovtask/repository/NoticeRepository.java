package com.example.xiaovtask.repository;

import android.net.Uri;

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

    public void analyzeNoticeImage(Uri imageUri, AppCallback<RecognitionResult> callback) {
        noticeAnalyzer.analyzeNoticeImage(imageUri, callback);
    }

    public void analyzeNoticeAudio(Uri audioUri, AppCallback<RecognitionResult> callback) {
        noticeAnalyzer.analyzeNoticeAudio(audioUri, callback);
    }
}
