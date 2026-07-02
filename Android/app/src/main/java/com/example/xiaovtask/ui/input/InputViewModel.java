package com.example.xiaovtask.ui.input;

import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.repository.NoticeRepository;
import com.example.xiaovtask.service.asr.VoiceRecorder;
import com.example.xiaovtask.service.asr.VoiceRecordingSession;

public class InputViewModel {
    private final NoticeRepository noticeRepository;
    private final VoiceRecordingSession voiceRecordingSession;
    private final MutableLiveData<AppResult<RecognitionResult>> recognitionResult = new MutableLiveData<>();
    private final MutableLiveData<AppResult<Uri>> voiceRecordingResult = new MutableLiveData<>();

    public InputViewModel(NoticeRepository noticeRepository, VoiceRecorder voiceRecorder) {
        this.noticeRepository = noticeRepository;
        voiceRecordingSession = new VoiceRecordingSession(voiceRecorder);
    }

    public LiveData<AppResult<RecognitionResult>> getRecognitionResult() {
        return recognitionResult;
    }

    public LiveData<AppResult<Uri>> getVoiceRecordingResult() {
        return voiceRecordingResult;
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

    public void startVoiceRecording() {
        voiceRecordingSession.start(this::handleVoiceRecordingResult);
    }

    public void stopVoiceRecording() {
        voiceRecordingSession.stop();
    }

    public void cancelVoiceRecording() {
        voiceRecordingSession.cancel();
    }

    public boolean isRecording() {
        return voiceRecordingSession.isRecording();
    }

    private void handleVoiceRecordingResult(AppResult<Uri> result) {
        voiceRecordingResult.setValue(result);
        if (result.getStatus() == AppResult.Status.SUCCESS && result.getData() != null) {
            analyzeNoticeAudio(result.getData());
        }
    }
}
