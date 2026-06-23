package com.example.xiaovtask.model;

/** 用户首选执行时段与已有计划的真实重叠信息。 */
public class TimeConflict {
    private final LearningActionCard conflictingTask;
    private final TimeSlot overlapSlot;

    public TimeConflict(LearningActionCard conflictingTask, TimeSlot overlapSlot) {
        this.conflictingTask = conflictingTask;
        this.overlapSlot = overlapSlot;
    }

    public LearningActionCard getConflictingTask() {
        return conflictingTask;
    }

    public TimeSlot getOverlapSlot() {
        return overlapSlot;
    }
}
