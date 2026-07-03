package com.example.xiaovtask.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 用户确认后交给 Repository 落库的执行计划。
 * 时间使用绝对毫秒值，避免后续层重复解析“今晚”等相对时间。
 */
public class TaskExecutionPlan {
    private final List<String> subtasks;
    private final long plannedStartTime;
    private final int focusMinutes;
    private final int reminderBeforeMinutes;
    private final long expectedUpdatedAt;

    public TaskExecutionPlan(
            List<String> subtasks,
            long plannedStartTime,
            int focusMinutes,
            int reminderBeforeMinutes
    ) {
        this(subtasks, plannedStartTime, focusMinutes, reminderBeforeMinutes, 0L);
    }

    public TaskExecutionPlan(
            List<String> subtasks,
            long plannedStartTime,
            int focusMinutes,
            int reminderBeforeMinutes,
            long expectedUpdatedAt
    ) {
        this.subtasks = Collections.unmodifiableList(new ArrayList<>(subtasks));
        this.plannedStartTime = plannedStartTime;
        this.focusMinutes = focusMinutes;
        this.reminderBeforeMinutes = reminderBeforeMinutes;
        this.expectedUpdatedAt = expectedUpdatedAt;
    }

    public List<String> getSubtasks() {
        return subtasks;
    }

    public long getPlannedStartTime() {
        return plannedStartTime;
    }

    public int getFocusMinutes() {
        return focusMinutes;
    }

    public int getReminderBeforeMinutes() {
        return reminderBeforeMinutes;
    }

    public long getExpectedUpdatedAt() {
        return expectedUpdatedAt;
    }

    public long getPlannedEndTime() {
        return plannedStartTime + focusMinutes * 60L * 1000L;
    }

    public long getReminderTime() {
        return plannedStartTime - reminderBeforeMinutes * 60L * 1000L;
    }
}
