package com.example.xiaovtask.constant;

/** 持久化幂等记录中的稳定操作类型。 */
public final class TaskOperationType {
    public static final String CREATE = "create";
    public static final String START = "start";
    public static final String COMPLETE = "complete";
    public static final String CANCEL = "cancel";
    public static final String DELETE = "delete";
    public static final String UPDATE_FIELD = "update_field";
    public static final String PLAN_EXECUTION = "plan_execution";
    public static final String PLAN_STUDY_DAY = "plan_study_day";
    public static final String REPLAN_STUDY_DAY = "replan_study_day";
    public static final String START_FOCUS = "start_focus";

    private TaskOperationType() {
    }
}
