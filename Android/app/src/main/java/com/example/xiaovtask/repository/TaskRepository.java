package com.example.xiaovtask.repository;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.DeleteCardResult;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.SaveCardResult;

import java.util.List;

public interface TaskRepository {
    void getAllTasks(AppCallback<List<LearningActionCard>> callback);

    void saveLearningCard(LearningActionCard card, AppCallback<SaveCardResult> callback);

    void startLearningCard(long cardId, AppCallback<DeleteCardResult> callback);

    void completeLearningCard(long cardId, AppCallback<DeleteCardResult> callback);

    void deleteLearningCard(long cardId, AppCallback<DeleteCardResult> callback);

    void cancelLearningCard(long cardId, AppCallback<DeleteCardResult> callback);

    void toggleSubtask(long subtaskId, String newStatus, AppCallback<Boolean> callback);
}
