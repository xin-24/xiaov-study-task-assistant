package com.example.xiaovtask.repository;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.DeleteCardResult;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.model.SaveCardResult;

import java.util.List;

public interface TaskRepository {
    void saveRecognitionResult(RecognitionResult result, AppCallback<SaveCardResult> callback);

    void getAllCards(AppCallback<List<LearningActionCard>> callback);

    void getCardById(long cardId, AppCallback<LearningActionCard> callback);

    void deleteCard(long cardId, AppCallback<DeleteCardResult> callback);
}
