package com.example.xiaovtask.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One model-proposed task block inside a validated multi-task study plan. */
public class StudyPlanItem {
    private final long taskId;
    private final String taskTitle;
    private final List<String> subtasks;
    private final long plannedStart;
    private final int focusMinutes;
    private final int reminderBeforeMinutes;
    private final long expectedUpdatedAt;
    private final int remainingMinutes;
    private final int allocatedMinutes;
    private final List<String> reasonCodes;

    public StudyPlanItem(
            long taskId,
            String taskTitle,
            List<String> subtasks,
            long plannedStart,
            int focusMinutes,
            int reminderBeforeMinutes
    ) {
        this(taskId, taskTitle, subtasks, plannedStart, focusMinutes, reminderBeforeMinutes, 0L);
    }

    public StudyPlanItem(
            long taskId,
            String taskTitle,
            List<String> subtasks,
            long plannedStart,
            int focusMinutes,
            int reminderBeforeMinutes,
            long expectedUpdatedAt
    ) {
        this(
                taskId, taskTitle, subtasks, plannedStart, focusMinutes,
                reminderBeforeMinutes, expectedUpdatedAt, 0, focusMinutes,
                Collections.emptyList()
        );
    }

    public StudyPlanItem(
            long taskId,
            String taskTitle,
            List<String> subtasks,
            long plannedStart,
            int focusMinutes,
            int reminderBeforeMinutes,
            long expectedUpdatedAt,
            int remainingMinutes,
            int allocatedMinutes,
            List<String> reasonCodes
    ) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.subtasks = Collections.unmodifiableList(new ArrayList<>(subtasks));
        this.plannedStart = plannedStart;
        this.focusMinutes = focusMinutes;
        this.reminderBeforeMinutes = reminderBeforeMinutes;
        this.expectedUpdatedAt = expectedUpdatedAt;
        this.remainingMinutes = remainingMinutes;
        this.allocatedMinutes = allocatedMinutes;
        this.reasonCodes = Collections.unmodifiableList(new ArrayList<>(reasonCodes));
    }

    public long getTaskId() { return taskId; }

    public String getTaskTitle() { return taskTitle; }

    public List<String> getSubtasks() { return subtasks; }

    public long getPlannedStart() { return plannedStart; }

    public int getFocusMinutes() { return focusMinutes; }

    public int getReminderBeforeMinutes() { return reminderBeforeMinutes; }

    public long getExpectedUpdatedAt() { return expectedUpdatedAt; }

    public int getRemainingMinutes() { return remainingMinutes; }

    public int getAllocatedMinutes() { return allocatedMinutes; }

    public List<String> getReasonCodes() { return reasonCodes; }

    public long getPlannedEnd() { return plannedStart + focusMinutes * 60L * 1000L; }

    public long getReminderTime() {
        return plannedStart - reminderBeforeMinutes * 60L * 1000L;
    }
}
