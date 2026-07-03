package com.example.xiaovtask.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** UI request shown when a natural-language target maps to multiple local tasks. */
public class TaskSelectionRequest {
    private final TaskAction action;
    private final List<LearningActionCard> candidates;

    public TaskSelectionRequest(TaskAction action, List<LearningActionCard> candidates) {
        this.action = action;
        this.candidates = Collections.unmodifiableList(new ArrayList<>(candidates));
    }

    public TaskAction getAction() { return action; }

    public List<LearningActionCard> getCandidates() { return candidates; }
}
