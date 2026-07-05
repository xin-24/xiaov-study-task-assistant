package com.example.xiaovtask.service.ask;

import com.example.xiaovtask.constant.ChatRole;
import com.example.xiaovtask.model.ChatMessage;

import java.util.List;

/** Fast local gate: read-only analysis uses streaming chat; possible mutations keep FC validation. */
public final class TaskActionIntentClassifier {
    private static final String[] ACTION_PHRASES = {
            "完成", "做完", "提交了", "开始", "取消", "放弃", "删除",
            "新建", "创建", "添加任务", "加到任务", "设置提醒", "提醒我",
            "记录", "记下", "记一下", "帮我记", "录入", "加入任务",
            "帮我安排", "怎么安排", "安排到", "制定学习计划", "重新安排", "重排",
            "拆解任务", "帮我拆解", "专注", "番茄钟", "计时",
            "结束", "终止", "停止任务", "修改", "更改", "改任务", "改成", "改到"
    };
    private static final String[] TASK_CONTEXT_PHRASES = {
            "任务", "待办", "作业", "考试", "截止", "ddl", "计划", "学习安排"
    };
    private static final String[] CLARIFICATION_PHRASES = {
            "截止时间", "什么时候", "几点", "哪一天", "哪一项", "哪个任务",
            "请补充", "请告诉", "麻烦告知", "想什么时候", "请确认", "是否"
    };

    private TaskActionIntentClassifier() {
    }

    public static boolean mightRequireFunctionCall(String userMessage) {
        return containsAny(userMessage, ACTION_PHRASES);
    }

    public static boolean needsTaskContext(String userMessage) {
        return containsAny(userMessage, TASK_CONTEXT_PHRASES);
    }

    /** 短回复也要延续上一轮未完成的任务操作澄清，不能退回只读聊天。 */
    public static boolean shouldUseActionFlow(
            String userMessage,
            List<ChatMessage> historyMessages
    ) {
        return mightRequireFunctionCall(userMessage)
                || followsActionClarification(historyMessages);
    }

    private static boolean followsActionClarification(List<ChatMessage> historyMessages) {
        if (historyMessages == null || historyMessages.isEmpty()) {
            return false;
        }
        int assistantIndex = findLatestAssistant(historyMessages);
        if (assistantIndex < 0 || !containsAny(
                historyMessages.get(assistantIndex).getContent(), CLARIFICATION_PHRASES
        )) {
            return false;
        }
        for (int i = assistantIndex - 1; i >= 0; i--) {
            ChatMessage message = historyMessages.get(i);
            if (ChatRole.USER.equals(message.getRole())) {
                return mightRequireFunctionCall(message.getContent());
            }
        }
        return false;
    }

    private static int findLatestAssistant(List<ChatMessage> historyMessages) {
        for (int i = historyMessages.size() - 1; i >= 0; i--) {
            if (ChatRole.ASSISTANT.equals(historyMessages.get(i).getRole())) {
                return i;
            }
        }
        return -1;
    }

    private static boolean containsAny(String userMessage, String[] phrases) {
        if (userMessage == null) {
            return false;
        }
        String normalized = userMessage.trim().toLowerCase();
        if (normalized.isEmpty()) {
            return false;
        }
        for (String phrase : phrases) {
            if (normalized.contains(phrase)) {
                return true;
            }
        }
        return false;
    }
}
