package com.example.xiaovtask.service.ask;

/** Fast local gate: read-only analysis uses streaming chat; possible mutations keep FC validation. */
public final class TaskActionIntentClassifier {
    private static final String[] ACTION_PHRASES = {
            "完成", "做完", "提交了", "开始", "取消", "放弃", "删除",
            "新建", "创建", "添加任务", "加到任务", "设置提醒", "提醒我",
            "帮我安排", "怎么安排", "安排到", "制定学习计划", "重新安排", "重排",
            "拆解任务", "帮我拆解", "专注", "番茄钟", "计时"
    };
    private static final String[] TASK_CONTEXT_PHRASES = {
            "任务", "待办", "作业", "考试", "截止", "ddl", "计划", "学习安排"
    };

    private TaskActionIntentClassifier() {
    }

    public static boolean mightRequireFunctionCall(String userMessage) {
        return containsAny(userMessage, ACTION_PHRASES);
    }

    public static boolean needsTaskContext(String userMessage) {
        return containsAny(userMessage, TASK_CONTEXT_PHRASES);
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
