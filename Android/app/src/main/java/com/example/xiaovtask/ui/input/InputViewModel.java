package com.example.xiaovtask.ui.input;

import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.repository.NoticeRepository;

public class InputViewModel {
    private final NoticeRepository noticeRepository;
    private final MutableLiveData<AppResult<RecognitionResult>> recognitionResult = new MutableLiveData<>();

    public InputViewModel(NoticeRepository noticeRepository) {
        this.noticeRepository = noticeRepository;
    }

    public LiveData<AppResult<RecognitionResult>> getRecognitionResult() {
        return recognitionResult;
    }

    public void analyzeNotice(String rawText) {
        if (rawText == null || rawText.trim().isEmpty()) {
            recognitionResult.setValue(AppResult.empty("请输入通知内容"));
            return;
        }
        noticeRepository.analyzeNotice(rawText, recognitionResult::setValue);
    }

    public void analyzeNoticeImage(Uri imageUri) {
        if (imageUri == null) {
            recognitionResult.setValue(AppResult.empty("请选择通知图片"));
            return;
        }
        noticeRepository.analyzeNoticeImage(imageUri, recognitionResult::setValue);
    }

    public void analyzeNoticeAudio(Uri audioUri) {
        if (audioUri == null) {
            recognitionResult.setValue(AppResult.empty("请选择语音文件"));
            return;
        }
        noticeRepository.analyzeNoticeAudio(audioUri, recognitionResult::setValue);
    }
}
