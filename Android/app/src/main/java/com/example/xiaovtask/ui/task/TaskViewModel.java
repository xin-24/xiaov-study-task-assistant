package com.example.xiaovtask.ui.task;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.DeleteCardResult;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.SubTask;
import com.example.xiaovtask.repository.TaskRepository;

import java.util.ArrayList;
import java.util.List;

public class TaskViewModel {
    private final TaskRepository taskRepository;
    private final MutableLiveData<AppResult<List<LearningActionCard>>> taskResult = new MutableLiveData<>();
    private final MutableLiveData<AppResult<DeleteCardResult>> actionResult = new MutableLiveData<>();
    private final List<LearningActionCard> allTasks = new ArrayList<>();
    private String currentStatusFilter;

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
        taskRepository.getAllTasks(result -> {
            if (result.getStatus() == AppResult.Status.SUCCESS && result.getData() != null) {
                allTasks.clear();
                allTasks.addAll(result.getData());
                publishFilteredTasks();
                return;
            }
            if (result.getStatus() == AppResult.Status.EMPTY) {
                allTasks.clear();
            }
            taskResult.setValue(result);
        });
    }

    public void setStatusFilter(String statusFilter) {
        currentStatusFilter = statusFilter;
        publishFilteredTasks();
    }

    public String getCurrentStatusFilter() {
        return currentStatusFilter;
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

    public void startTask(long cardId) {
        taskRepository.startLearningCard(cardId, result -> {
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

    public void toggleSubtask(long subtaskId, boolean checked) {
        String newStatus = checked ? TaskStatus.DONE : TaskStatus.TODO;
        taskRepository.toggleSubtask(subtaskId, newStatus, result -> {
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                loadTasks();
            }
        });
    }

    private void publishFilteredTasks() {
        if (allTasks.isEmpty()) {
            taskResult.setValue(AppResult.empty("暂无学习任务"));
            return;
        }
        List<LearningActionCard> filteredTasks = new ArrayList<>();
        for (LearningActionCard task : allTasks) {
            if (matchesCurrentFilter(task)) {
                filteredTasks.add(task);
            }
        }
        if (filteredTasks.isEmpty()) {
            taskResult.setValue(AppResult.empty(getEmptyMessageForFilter()));
            return;
        }
        taskResult.setValue(AppResult.success(filteredTasks));
    }

    private String getEmptyMessageForFilter() {
        if (TaskStatus.TODO.equals(currentStatusFilter)) {
            return "暂无待办任务";
        }
        if (TaskStatus.DOING.equals(currentStatusFilter)) {
            return "暂无进行中任务";
        }
        if (TaskStatus.DONE.equals(currentStatusFilter)) {
            return "暂无已结束任务";
        }
        return "暂无学习任务";
    }

    private boolean matchesCurrentFilter(LearningActionCard task) {
        if (currentStatusFilter == null) {
            return true;
        }
        if (TaskStatus.DONE.equals(currentStatusFilter)) {
            return TaskStatus.DONE.equals(task.getStatus()) || TaskStatus.ENDED.equals(task.getStatus());
        }
        return currentStatusFilter.equals(task.getStatus());
    }
}
