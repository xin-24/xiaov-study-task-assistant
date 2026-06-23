package com.example.xiaovtask.constant;

/** 风险计算的结构化原因码；展示文案由 UI 层映射到 strings.xml。 */
public final class ReasonCode {
    public static final String PAST_DEADLINE = "past_deadline";
    public static final String DUE_WITHIN_24_HOURS = "due_within_24_hours";
    public static final String DUE_WITHIN_72_HOURS = "due_within_72_hours";
    public static final String PAST_LATEST_START_TIME = "past_latest_start_time";
    public static final String SUBTASKS_INCOMPLETE = "subtasks_incomplete";
    public static final String URGENT_NOTICE = "urgent_notice";
    public static final String ALREADY_DOING = "already_doing";

    private ReasonCode() {
    }
}
