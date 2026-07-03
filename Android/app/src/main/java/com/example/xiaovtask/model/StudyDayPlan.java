package com.example.xiaovtask.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** User-confirmed daily plan proposal; Repository validates it again before any write. */
public class StudyDayPlan {
    private final String operationId;
    private final String actionType;
    private final List<StudyPlanItem> items;

    public StudyDayPlan(String operationId, String actionType, List<StudyPlanItem> items) {
        this.operationId = operationId;
        this.actionType = actionType;
        this.items = Collections.unmodifiableList(new ArrayList<>(items));
    }

    public String getOperationId() { return operationId; }

    public String getActionType() { return actionType; }

    public List<StudyPlanItem> getItems() { return items; }
}
