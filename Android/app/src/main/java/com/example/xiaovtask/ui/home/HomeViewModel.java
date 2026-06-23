package com.example.xiaovtask.ui.home;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.PlanningAdvice;
import com.example.xiaovtask.model.ProactivePrompt;
import com.example.xiaovtask.repository.PlanningRepository;
import com.example.xiaovtask.repository.ProactivePromptRepository;
import com.example.xiaovtask.repository.TaskRepository;

import java.util.List;

public class HomeViewModel {
    private final TaskRepository taskRepository;
    private final PlanningRepository planningRepository;
    private final ProactivePromptRepository proactivePromptRepository;
    private final MutableLiveData<AppResult<HomeDashboardState>> homeResult = new MutableLiveData<>();
    private final MutableLiveData<Boolean> adviceLoadFailed = new MutableLiveData<>();
    private final MutableLiveData<Boolean> careLoadFailed = new MutableLiveData<>();
    private HomeDashboardState latestDashboardState;
    private PlanningAdvice latestPlanningAdvice;
    private ProactivePrompt latestProactivePrompt;
    private boolean hasDashboardState;
    private long loadRequestId;

    public HomeViewModel(
            TaskRepository taskRepository,
            PlanningRepository planningRepository,
            ProactivePromptRepository proactivePromptRepository
    ) {
        this.taskRepository = taskRepository;
        this.planningRepository = planningRepository;
        this.proactivePromptRepository = proactivePromptRepository;
    }

    public LiveData<AppResult<HomeDashboardState>> getHomeResult() {
        return homeResult;
    }

    public LiveData<Boolean> getAdviceLoadFailed() {
        return adviceLoadFailed;
    }

    public LiveData<Boolean> getCareLoadFailed() {
        return careLoadFailed;
    }

    public void loadHome() {
        final long currentRequestId = ++loadRequestId;
        latestDashboardState = null;
        latestPlanningAdvice = null;
        latestProactivePrompt = null;
        hasDashboardState = false;
        adviceLoadFailed.setValue(false);
        careLoadFailed.setValue(false);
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

        proactivePromptRepository.getProactivePrompt(result -> {
            if (currentRequestId != loadRequestId || result.getStatus() == AppResult.Status.LOADING) {
                return;
            }
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                latestProactivePrompt = result.getData();
                publishDashboardState();
                return;
            }
            if (result.getStatus() == AppResult.Status.EMPTY) {
                latestProactivePrompt = null;
                publishDashboardState();
                return;
            }
            careLoadFailed.setValue(true);
        });
    }

    private void publishDashboardState() {
        if (!hasDashboardState || latestDashboardState == null) {
            return;
        }
        homeResult.setValue(AppResult.success(
                latestDashboardState
                        .withPlanningAdvice(latestPlanningAdvice)
                        .withProactivePrompt(latestProactivePrompt)
        ));
    }
}
