package com.example.xiaovtask.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 用户确认前展示的计划建议，不会直接写入数据库。 */
public class PlanPreview {
    private final TimeSlot suggestedSlot;
    private final List<TimeSlot> alternatives;
    private final List<TimeConflict> conflicts;

    public PlanPreview(
            TimeSlot suggestedSlot,
            List<TimeSlot> alternatives,
            List<TimeConflict> conflicts
    ) {
        this.suggestedSlot = suggestedSlot;
        this.alternatives = Collections.unmodifiableList(new ArrayList<>(alternatives));
        this.conflicts = Collections.unmodifiableList(new ArrayList<>(conflicts));
    }

    public TimeSlot getSuggestedSlot() {
        return suggestedSlot;
    }

    public List<TimeSlot> getAlternatives() {
        return alternatives;
    }

    public List<TimeConflict> getConflicts() {
        return conflicts;
    }

    public boolean hasConflict() {
        return !conflicts.isEmpty();
    }
}
