package com.example.xiaovtask.service.ask;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AssistantResponseType;
import com.example.xiaovtask.constant.ChatRole;
import com.example.xiaovtask.model.ChatMessage;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.TaskAction;
import com.example.xiaovtask.util.AppExecutors;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class LocalAskVService implements AskVService {
    private final AppExecutors appExecutors;

    public LocalAskVService(AppExecutors appExecutors) {
        this.appExecutors = appExecutors;
    }

    @Override
    public void ask(List<ChatMessage> messages, AppCallback<String> callback) {
        appExecutors.networkIO(() -> {
            String question = findLastUserQuestion(messages);
            String answer = buildAnswer(question);
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(answer)));
        });
    }

    @Override
    public void askWithTaskContext(
            List<ChatMessage> messages,
            List<LearningActionCard> taskCandidates,
            AppCallback<String> callback
    ) {
        ask(messages, callback);
    }

    @Override
    public void parseAction(String userMessage, AppCallback<TaskAction> callback) {
        // Mock实现：始终返回无操作意图
        TaskAction action = new TaskAction();
        action.setResponseType(AssistantResponseType.REPLY);
        action.setMatchType("not_applicable");
        action.setHasAction(false);
        action.setAction("none");
        action.setConfidence(0.0);
        appExecutors.mainThread(() -> callback.onResult(AppResult.success(action)));
    }

    @Override
    public void askWithActions(
            List<ChatMessage> messages,
            List<LearningActionCard> taskCandidates,
            String operationId,
            AppCallback<TaskAction> callback
    ) {
        TaskAction action = new TaskAction();
        action.setResponseType(AssistantResponseType.REPLY);
        action.setMatchType("not_applicable");
        action.setHasAction(false);
        action.setAction("none");
        action.setOperationId(operationId);
        action.setReply("小V当前处于离线模式。");
        callback.onResult(AppResult.success(action));
    }

    private String findLastUserQuestion(List<ChatMessage> messages) {
        if (messages == null) {
            return "";
        }
        for (int i = messages.size() - 1; i >= 0; i--) {
            ChatMessage message = messages.get(i);
            if (ChatRole.USER.equals(message.getRole())) {
                return message.getContent();
            }
        }
        return "";
    }

    private String buildAnswer(String question) {
        if (question != null && (question.contains("几点")
                || question.contains("时间")
                || question.contains("几号")
                || question.contains("日期")
                || question.contains("星期"))) {
            SimpleDateFormat formatter = new SimpleDateFormat(
                    "yyyy年M月d日 HH:mm（EEEE）",
                    Locale.CHINA
            );
            formatter.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
            return "当前设备时间是 " + formatter.format(new Date(System.currentTimeMillis())) + "。";
        }
        if (question != null && question.contains("今天")) {
            return "你今天可以先处理截止时间最近的学习任务，完成后再检查材料是否齐全。";
        }
        if (question != null && question.contains("提醒")) {
            return "已保存的学习行动卡会按确认页里的提前提醒时间注册系统提醒。";
        }
        return "我可以帮你整理学习任务、查看截止时间，并把通知变成可执行的学习行动卡。";
    }
}
