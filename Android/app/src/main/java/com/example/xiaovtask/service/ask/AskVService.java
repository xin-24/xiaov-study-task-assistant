package com.example.xiaovtask.service.ask;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.AssistantAnswer;
import com.example.xiaovtask.model.LearningActionCard;

import java.util.List;

public interface AskVService {
    void ask(String question, List<LearningActionCard> cards, AppCallback<AssistantAnswer> callback);
}
