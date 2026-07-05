package com.example.xiaovtask.service.ask;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.ChatMessage;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.TaskAction;
import com.example.xiaovtask.model.UserProfile;

import java.util.List;

public interface AskVService {
    default void ask(List<ChatMessage> messages, AppCallback<String> callback) {
        ask(messages, null, callback);
    }

    /** 普通问答，同时携带用户明确保存的本地个人档案。 */
    void ask(
            List<ChatMessage> messages,
            UserProfile userProfile,
            AppCallback<String> callback
    );

    /** Read-only task analysis with a server-sanitized task snapshot and streaming response. */
    default void askWithTaskContext(
            List<ChatMessage> messages,
            List<LearningActionCard> taskCandidates,
            AppCallback<String> callback
    ) {
        askWithTaskContext(messages, taskCandidates, null, callback);
    }

    void askWithTaskContext(
            List<ChatMessage> messages,
            List<LearningActionCard> taskCandidates,
            UserProfile userProfile,
            AppCallback<String> callback
    );

    /** 解析用户消息中的任务操作意图 */
    void parseAction(String userMessage, AppCallback<TaskAction> callback);

    /** One model turn that either replies normally or proposes a validated FC action. */
    default void askWithActions(
            List<ChatMessage> messages,
            List<LearningActionCard> taskCandidates,
            String operationId,
            AppCallback<TaskAction> callback
    ) {
        askWithActions(messages, taskCandidates, null, operationId, callback);
    }

    void askWithActions(
            List<ChatMessage> messages,
            List<LearningActionCard> taskCandidates,
            UserProfile userProfile,
            String operationId,
            AppCallback<TaskAction> callback
    );
}
