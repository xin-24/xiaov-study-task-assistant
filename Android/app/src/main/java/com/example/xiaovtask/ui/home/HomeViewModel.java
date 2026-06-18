package com.example.xiaovtask.ui.home;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.repository.TaskRepository;

import java.util.List;

public class HomeViewModel {
    private final TaskRepository taskRepository;
    private final MutableLiveData<AppResult<HomeDashboardState>> homeResult = new MutableLiveData<>();

    public HomeViewModel(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    public LiveData<AppResult<HomeDashboardState>> getHomeResult() {
        return homeResult;
    }

    public void loadHome() {
        taskRepository.getAllTasks(result -> {
            if (result.getStatus() == AppResult.Status.LOADING) {
                homeResult.setValue(AppResult.loading());
                return;
            }
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                List<LearningActionCard> tasks = result.getData();
                homeResult.setValue(AppResult.success(HomeDashboardState.fromTasks(tasks)));
                return;
            }
            if (result.getStatus() == AppResult.Status.EMPTY) {
                homeResult.setValue(AppResult.success(HomeDashboardState.empty()));
                return;
            }
            homeResult.setValue(AppResult.error(result.getMessage(), result.getThrowable()));
        });
    }
}
