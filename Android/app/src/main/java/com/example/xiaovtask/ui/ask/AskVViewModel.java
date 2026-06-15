package com.example.xiaovtask.ui.ask;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.service.ask.AskVService;

public class AskVViewModel {
    private final AskVService askVService;
    private final MutableLiveData<AppResult<String>> answerResult = new MutableLiveData<>();

    public AskVViewModel(AskVService askVService) {
        this.askVService = askVService;
    }

    public LiveData<AppResult<String>> getAnswerResult() {
        return answerResult;
    }

    public void ask(String question) {
        if (question == null || question.trim().isEmpty()) {
            answerResult.setValue(AppResult.empty("请输入问题"));
            return;
        }
        askVService.ask(question, answerResult::setValue);
    }
}
