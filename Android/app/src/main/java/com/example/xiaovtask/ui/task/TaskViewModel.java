package com.example.xiaovtask.ui.task;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.DeleteCardResult;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.repository.TaskRepository;

import java.util.List;

public class TaskViewModel {
    private final TaskRepository taskRepository;
    private final MutableLiveData<AppResult<List<LearningActionCard>>> taskResult = new MutableLiveData<>();
    private final MutableLiveData<AppResult<DeleteCardResult>> actionResult = new MutableLiveData<>();

    public TaskViewModel(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    public LiveData<AppResult<List<LearningActionCard>>> getTaskResult() {
        return taskResult;
    }

    public LiveData<AppResult<DeleteCardResult>> getActionResult() {
        return actionResult;
    }

    public void loadTasks() {
        taskRepository.getAllTasks(taskResult::setValue);
    }

    public void deleteTask(long cardId) {
        taskRepository.deleteLearningCard(cardId, result -> {
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                actionResult.setValue(result);
                loadTasks();
                return;
            }
            taskResult.setValue(AppResult.error(result.getMessage(), result.getThrowable()));
        });
    }

    public void cancelTask(long cardId) {
        taskRepository.cancelLearningCard(cardId, result -> {
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                actionResult.setValue(result);
                loadTasks();
                return;
            }
            taskResult.setValue(AppResult.error(result.getMessage(), result.getThrowable()));
        });
    }
}
