package com.example.xiaovtask.service.ask;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.ChatMessage;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.TaskAction;

import java.util.List;

public interface AskVService {
    void ask(List<ChatMessage> messages, AppCallback<String> callback);

    /** Read-only task analysis with a server-sanitized task snapshot and streaming response. */
    void askWithTaskContext(
            List<ChatMessage> messages,
            List<LearningActionCard> taskCandidates,
            AppCallback<String> callback
    );

    /** 解析用户消息中的任务操作意图 */
    void parseAction(String userMessage, AppCallback<TaskAction> callback);

    /** One model turn that either replies normally or proposes a validated FC action. */
    void askWithActions(
            List<ChatMessage> messages,
            List<LearningActionCard> taskCandidates,
            String operationId,
            AppCallback<TaskAction> callback
    );
}
