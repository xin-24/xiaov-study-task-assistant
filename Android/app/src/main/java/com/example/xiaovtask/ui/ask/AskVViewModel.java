package com.example.xiaovtask.ui.ask;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.ChatMessage;
import com.example.xiaovtask.repository.ChatRepository;

import java.util.List;

public class AskVViewModel {
    private final ChatRepository chatRepository;
    private final MutableLiveData<AppResult<List<ChatMessage>>> messageResult = new MutableLiveData<>();

    public AskVViewModel(ChatRepository chatRepository) {
        this.chatRepository = chatRepository;
    }

    public LiveData<AppResult<List<ChatMessage>>> getMessageResult() {
        return messageResult;
    }

    public void loadMessages() {
        chatRepository.getMessages(messageResult::setValue);
    }

    public void ask(String question) {
        if (question == null || question.trim().isEmpty()) {
            messageResult.setValue(AppResult.error("请输入问题", null));
            return;
        }
        chatRepository.ask(question, messageResult::setValue);
    }
}
