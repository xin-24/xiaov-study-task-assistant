package com.example.xiaovtask.service.ask;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.ChatMessage;

import java.util.List;

public interface AskVService {
    void ask(List<ChatMessage> messages, AppCallback<String> callback);
}
