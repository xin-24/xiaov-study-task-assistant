package com.example.xiaovtask.model;

/** 生成新任务执行计划的输入参数。 */
public class PlanRequest {
    private final long deadlineMillis;
    private final int estimatedDurationMinutes;
    private final Long preferredStartMillis;

    public PlanRequest(long deadlineMillis, int estimatedDurationMinutes, Long preferredStartMillis) {
        this.deadlineMillis = deadlineMillis;
        this.estimatedDurationMinutes = estimatedDurationMinutes;
        this.preferredStartMillis = preferredStartMillis;
    }

    public long getDeadlineMillis() {
        return deadlineMillis;
    }

    public int getEstimatedDurationMinutes() {
        return estimatedDurationMinutes;
    }

    public Long getPreferredStartMillis() {
        return preferredStartMillis;
    }
}
