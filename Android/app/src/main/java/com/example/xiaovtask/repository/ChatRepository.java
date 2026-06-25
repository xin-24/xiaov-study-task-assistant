package com.example.xiaovtask.repository;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.ChatMessage;

import java.util.List;

public interface ChatRepository {
    void getMessages(AppCallback<List<ChatMessage>> callback);

    void ask(String question, AppCallback<List<ChatMessage>> callback);

    void retryFailedMessage(long assistantMessageId, AppCallback<List<ChatMessage>> callback);

    void clearMessages(AppCallback<List<ChatMessage>> callback);
}
