package com.example.xiaovtask.constant;

/** 仅描述当前任务负荷，不用于推断用户真实情绪。 */
public final class TaskPressureLevel {
    public static final String RELAXED = "relaxed";
    public static final String NORMAL = "normal";
    public static final String PRESSURED = "pressured";
    public static final String OVERLOADED = "overloaded";

    private TaskPressureLevel() {
    }
}
