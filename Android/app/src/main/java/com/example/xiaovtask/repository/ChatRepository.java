package com.example.xiaovtask.repository;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.ChatMessage;
import com.example.xiaovtask.model.TaskAction;

import java.util.List;

public interface ChatRepository {
    void getMessages(AppCallback<List<ChatMessage>> callback);

    void ask(String question, AppCallback<List<ChatMessage>> callback);

    /** One model turn returns both the visible reply and an optional FC proposal. */
    default void ask(
            String question,
            AppCallback<List<ChatMessage>> callback,
            AppCallback<TaskAction> actionCallback
    ) {
        ask(question, callback);
    }

    void retryFailedMessage(long assistantMessageId, AppCallback<List<ChatMessage>> callback);

    default void appendAssistantMessage(
            String content,
            AppCallback<List<ChatMessage>> callback
    ) {
        callback.onResult(AppResult.error("当前聊天存储不支持追加消息", null));
    }

    void clearMessages(AppCallback<List<ChatMessage>> callback);
}
