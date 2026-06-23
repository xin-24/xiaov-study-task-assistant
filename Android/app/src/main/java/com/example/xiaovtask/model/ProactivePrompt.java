package com.example.xiaovtask.model;

/**
 * 应用内关怀提示的结构化事实数据。
 * UI 根据 type、任务标题和数量映射 strings.xml 文案，不在此模型保存展示文字。
 */
public class ProactivePrompt {
    public static final String TYPE_DUE_SOON = "due_soon";
    public static final String TYPE_STALLED = "stalled";
    public static final String TYPE_HIGH_LOAD = "high_load";
    public static final String TYPE_COMPLETION = "completion";

    private final String type;
    private final String pressureLevel;
    private final Long relatedTaskId;
    private final String relatedTaskTitle;
    private final int relatedCount;
    private final long generatedAt;

    public ProactivePrompt(
            String type,
            String pressureLevel,
            Long relatedTaskId,
            String relatedTaskTitle,
            int relatedCount,
            long generatedAt
    ) {
        this.type = type;
        this.pressureLevel = pressureLevel;
        this.relatedTaskId = relatedTaskId;
        this.relatedTaskTitle = relatedTaskTitle;
        this.relatedCount = relatedCount;
        this.generatedAt = generatedAt;
    }

    public String getType() {
        return type;
    }

    public String getPressureLevel() {
        return pressureLevel;
    }

    public Long getRelatedTaskId() {
        return relatedTaskId;
    }

    public String getRelatedTaskTitle() {
        return relatedTaskTitle;
    }

    public int getRelatedCount() {
        return relatedCount;
    }

    public long getGeneratedAt() {
        return generatedAt;
    }
}
