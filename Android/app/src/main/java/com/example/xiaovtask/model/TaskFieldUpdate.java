package com.example.xiaovtask.model;

/** 用户确认后交给Repository执行的单字段任务修改。 */
public class TaskFieldUpdate {
    public static final String FIELD_TITLE = "title";
    public static final String FIELD_COURSE = "course";
    public static final String FIELD_DEADLINE = "deadline";
    public static final String FIELD_ESTIMATED_DURATION = "estimated_duration_minutes";

    private final String field;
    private final String value;
    private final long deadline;
    private final int estimatedDurationMinutes;
    private final long expectedUpdatedAt;

    public TaskFieldUpdate(
            String field,
            String value,
            long deadline,
            int estimatedDurationMinutes,
            long expectedUpdatedAt
    ) {
        this.field = field;
        this.value = value;
        this.deadline = deadline;
        this.estimatedDurationMinutes = estimatedDurationMinutes;
        this.expectedUpdatedAt = expectedUpdatedAt;
    }

    public String getField() { return field; }

    public String getValue() { return value; }

    public long getDeadline() { return deadline; }

    public int getEstimatedDurationMinutes() { return estimatedDurationMinutes; }

    public long getExpectedUpdatedAt() { return expectedUpdatedAt; }
}
