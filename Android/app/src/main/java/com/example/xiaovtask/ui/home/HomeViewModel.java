package com.example.xiaovtask.ui.home;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.PlanningAdvice;
import com.example.xiaovtask.repository.PlanningRepository;
import com.example.xiaovtask.repository.TaskRepository;

import java.util.List;

public class HomeViewModel {
    private final TaskRepository taskRepository;
    private final PlanningRepository planningRepository;
    private final MutableLiveData<AppResult<HomeDashboardState>> homeResult = new MutableLiveData<>();
    private final MutableLiveData<Boolean> adviceLoadFailed = new MutableLiveData<>();
    private HomeDashboardState latestDashboardState;
    private PlanningAdvice latestPlanningAdvice;
    private boolean hasDashboardState;
    private long loadRequestId;

    public HomeViewModel(
            TaskRepository taskRepository,
            PlanningRepository planningRepository
    ) {
        this.taskRepository = taskRepository;
        this.planningRepository = planningRepository;
    }

    public LiveData<AppResult<HomeDashboardState>> getHomeResult() {
        return homeResult;
    }

    public LiveData<Boolean> getAdviceLoadFailed() {
        return adviceLoadFailed;
    }

    public void loadHome() {
        final long currentRequestId = ++loadRequestId;
        latestDashboardState = null;
        latestPlanningAdvice = null;
        hasDashboardState = false;
        adviceLoadFailed.setValue(false);
        taskRepository.getAllTasks(result -> {
            if (currentRequestId != loadRequestId) {
                return;
            }
            if (result.getStatus() == AppResult.Status.LOADING) {
                homeResult.setValue(AppResult.loading());
                return;
            }
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                List<LearningActionCard> tasks = result.getData();
                latestDashboardState = HomeDashboardState.fromTasks(tasks);
                hasDashboardState = true;
                publishDashboardState();
                return;
            }
            if (result.getStatus() == AppResult.Status.EMPTY) {
                latestDashboardState = HomeDashboardState.empty();
                hasDashboardState = true;
                publishDashboardState();
                return;
            }
            homeResult.setValue(AppResult.error(result.getMessage(), result.getThrowable()));
        });

        planningRepository.getPlanningAdvice(result -> {
            if (currentRequestId != loadRequestId || result.getStatus() == AppResult.Status.LOADING) {
                return;
            }
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                latestPlanningAdvice = result.getData();
                publishDashboardState();
                return;
            }
            if (result.getStatus() == AppResult.Status.EMPTY) {
                latestPlanningAdvice = null;
                publishDashboardState();
                return;
            }
            adviceLoadFailed.setValue(true);
        });
    }

    private void publishDashboardState() {
        if (!hasDashboardState || latestDashboardState == null) {
            return;
        }
        homeResult.setValue(AppResult.success(
                latestDashboardState.withPlanningAdvice(latestPlanningAdvice)
        ));
    }
}
