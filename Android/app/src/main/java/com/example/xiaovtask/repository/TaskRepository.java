package com.example.xiaovtask.repository;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.DeleteCardResult;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.SaveCardResult;
import com.example.xiaovtask.model.PlanTaskResult;
import com.example.xiaovtask.model.TaskExecutionPlan;
import com.example.xiaovtask.model.StudyDayPlan;
import com.example.xiaovtask.model.StudyPlanApplyResult;
import com.example.xiaovtask.model.TaskFieldUpdate;
import com.example.xiaovtask.model.UpdateTaskResult;

import java.util.List;

public interface TaskRepository {
    void getAllTasks(AppCallback<List<LearningActionCard>> callback);

    void saveLearningCard(LearningActionCard card, AppCallback<SaveCardResult> callback);

    void saveLearningCard(
            LearningActionCard card,
            String operationId,
            AppCallback<SaveCardResult> callback
    );

    void startLearningCard(long cardId, AppCallback<DeleteCardResult> callback);

    void startLearningCard(long cardId, long expectedUpdatedAt, AppCallback<DeleteCardResult> callback);

    void startLearningCard(
            long cardId,
            long expectedUpdatedAt,
            String operationId,
            AppCallback<DeleteCardResult> callback
    );

    void completeLearningCard(long cardId, AppCallback<DeleteCardResult> callback);

    void completeLearningCard(long cardId, long expectedUpdatedAt, AppCallback<DeleteCardResult> callback);

    void completeLearningCard(
            long cardId,
            long expectedUpdatedAt,
            String operationId,
            AppCallback<DeleteCardResult> callback
    );

    void deleteLearningCard(long cardId, AppCallback<DeleteCardResult> callback);

    void deleteLearningCard(long cardId, long expectedUpdatedAt, AppCallback<DeleteCardResult> callback);

    void deleteLearningCard(
            long cardId,
            long expectedUpdatedAt,
            String operationId,
            AppCallback<DeleteCardResult> callback
    );

    void cancelLearningCard(long cardId, AppCallback<DeleteCardResult> callback);

    void cancelLearningCard(long cardId, long expectedUpdatedAt, AppCallback<DeleteCardResult> callback);

    void cancelLearningCard(
            long cardId,
            long expectedUpdatedAt,
            String operationId,
            AppCallback<DeleteCardResult> callback
    );

    void planTaskExecution(
            long cardId,
            TaskExecutionPlan plan,
            AppCallback<PlanTaskResult> callback
    );

    void planTaskExecution(
            long cardId,
            TaskExecutionPlan plan,
            String operationId,
            AppCallback<PlanTaskResult> callback
    );

    void applyStudyDayPlan(
            StudyDayPlan plan,
            AppCallback<StudyPlanApplyResult> callback
    );

    void updateTaskField(
            long cardId,
            TaskFieldUpdate update,
            String operationId,
            AppCallback<UpdateTaskResult> callback
    );

    void toggleSubtask(long subtaskId, String newStatus, AppCallback<Boolean> callback);
}
