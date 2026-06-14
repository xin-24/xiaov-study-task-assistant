package com.example.xiaovtask.model;

import java.util.ArrayList;
import java.util.List;

public class AssistantAnswer {
    private String answer;
    private List<Long> relatedCardIds = new ArrayList<>();
    private String suggestedAction;

    public AssistantAnswer(String answer, List<Long> relatedCardIds, String suggestedAction) {
        this.answer = answer;
        if (relatedCardIds != null) {
            this.relatedCardIds = relatedCardIds;
        }
        this.suggestedAction = suggestedAction;
    }

    public String getAnswer() {
        return answer;
    }

    public List<Long> getRelatedCardIds() {
        return relatedCardIds;
    }

    public String getSuggestedAction() {
        return suggestedAction;
    }
}
