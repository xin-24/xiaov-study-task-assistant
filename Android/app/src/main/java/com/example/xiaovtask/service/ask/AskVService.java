package com.example.xiaovtask.service.ask;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.ChatMessage;
import com.example.xiaovtask.model.TaskAction;

import java.util.List;

public interface AskVService {
    void ask(List<ChatMessage> messages, AppCallback<String> callback);

    /** 解析用户消息中的任务操作意图 */
    void parseAction(String userMessage, AppCallback<TaskAction> callback);
}
