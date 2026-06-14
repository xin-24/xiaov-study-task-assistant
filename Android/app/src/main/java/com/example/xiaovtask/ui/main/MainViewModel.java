package com.example.xiaovtask.ui.main;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.NoticeSource;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.model.SaveCardResult;
import com.example.xiaovtask.repository.TaskRepository;
import com.example.xiaovtask.service.ai.NoticeAnalyzer;
import com.example.xiaovtask.service.ocr.OcrService;

public class MainViewModel {
    private final OcrService ocrService;
    private final NoticeAnalyzer noticeAnalyzer;
    private final TaskRepository taskRepository;

    public MainViewModel(
            OcrService ocrService,
            NoticeAnalyzer noticeAnalyzer,
            TaskRepository taskRepository
    ) {
        this.ocrService = ocrService;
        this.noticeAnalyzer = noticeAnalyzer;
        this.taskRepository = taskRepository;
    }

    public void runSampleRecognition(AppCallback<RecognitionResult> callback) {
        ocrService.recognize("local_screenshot_001", ocrResult -> {
            if (ocrResult.getStatus() == AppResult.Status.SUCCESS) {
                analyzeNoticeSource(ocrResult.getData(), callback);
                return;
            }
            callback.onResult(AppResult.emptyOrForward(ocrResult));
        });
    }

    public void saveRecognitionResult(RecognitionResult result, AppCallback<SaveCardResult> callback) {
        taskRepository.saveRecognitionResult(result, callback);
    }

    private void analyzeNoticeSource(NoticeSource source, AppCallback<RecognitionResult> callback) {
        noticeAnalyzer.analyze(source, callback);
    }
}
