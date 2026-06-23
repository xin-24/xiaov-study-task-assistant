package com.example.xiaovtask.ui.task;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.DeleteCardResult;
import com.example.xiaovtask.model.FocusSession;
import com.example.xiaovtask.model.FocusTimerState;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.repository.FocusRepository;
import com.example.xiaovtask.repository.TaskRepository;
import com.example.xiaovtask.service.focus.FocusTimerManager;

import java.util.ArrayList;
import java.util.List;

/** 任务页的状态转发与专注会话协调，不直接访问 SQLite。 */
public class TaskViewModel {
    private static final String FOCUS_SESSION_UNAVAILABLE = "FOCUS_SESSION_UNAVAILABLE";

    private final TaskRepository taskRepository;
    private final FocusRepository focusRepository;
    private final FocusTimerManager focusTimerManager;
    private final MutableLiveData<AppResult<List<LearningActionCard>>> taskResult = new MutableLiveData<>();
    private final MutableLiveData<AppResult<DeleteCardResult>> actionResult = new MutableLiveData<>();
    private final MutableLiveData<AppResult<FocusSession>> focusResult = new MutableLiveData<>();
    private final MutableLiveData<FocusTimerState> focusTimerState = new MutableLiveData<>();
    private final List<LearningActionCard> allTasks = new ArrayList<>();
    private String currentStatusFilter;
    private FocusSession activeFocusSession;
    private boolean finishingFocusSession;

    public TaskViewModel(
            TaskRepository taskRepository,
            FocusRepository focusRepository,
            FocusTimerManager focusTimerManager
    ) {
        this.taskRepository = taskRepository;
        this.focusRepository = focusRepository;
        this.focusTimerManager = focusTimerManager;
    }

    public LiveData<AppResult<List<LearningActionCard>>> getTaskResult() {
        return taskResult;
    }

    public LiveData<AppResult<DeleteCardResult>> getActionResult() {
        return actionResult;
    }

    public LiveData<AppResult<FocusSession>> getFocusResult() {
        return focusResult;
    }

    public LiveData<FocusTimerState> getFocusTimerState() {
        return focusTimerState;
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

    public void restoreActiveFocusSession() {
        focusRepository.getActiveFocusSession(result -> {
            if (result.getStatus() == AppResult.Status.SUCCESS && result.getData() != null) {
                activeFocusSession = result.getData();
                attachFocusTimer(activeFocusSession);
                return;
            }
            if (result.getStatus() == AppResult.Status.EMPTY) {
                activeFocusSession = null;
                focusTimerManager.clear();
                focusTimerState.setValue(null);
                return;
            }
            if (result.getStatus() == AppResult.Status.ERROR) {
                focusResult.setValue(result);
            }
        });
    }

    public void startFocusSession(long cardId) {
        focusRepository.startFocusSession(
                cardId,
                FocusTimerManager.DEFAULT_FOCUS_MINUTES,
                result -> {
                    if (result.getStatus() == AppResult.Status.SUCCESS && result.getData() != null) {
                        activeFocusSession = result.getData();
                        attachFocusTimer(activeFocusSession);
                        focusResult.setValue(result);
                        loadTasks();
                        return;
                    }
                    if (result.getStatus() == AppResult.Status.ERROR) {
                        focusResult.setValue(result);
                    }
                }
        );
    }

    public void pauseFocusSession() {
        if (activeFocusSession == null) {
            publishFocusUnavailable();
            return;
        }
        focusRepository.pauseFocusSession(activeFocusSession.getId(), result -> updateFocusState(result, false));
    }

    public void resumeFocusSession() {
        if (activeFocusSession == null) {
            publishFocusUnavailable();
            return;
        }
        focusRepository.resumeFocusSession(activeFocusSession.getId(), result -> updateFocusState(result, false));
    }

    public void finishFocusSession(boolean completed) {
        if (activeFocusSession == null || finishingFocusSession) {
            return;
        }
        finishingFocusSession = true;
        focusRepository.finishFocusSession(activeFocusSession.getId(), completed, result -> {
            finishingFocusSession = false;
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                activeFocusSession = null;
                focusTimerManager.clear();
                focusTimerState.setValue(null);
                focusResult.setValue(result);
                loadTasks();
                return;
            }
            if (result.getStatus() == AppResult.Status.ERROR) {
                focusResult.setValue(result);
            }
        });
    }

    /** 页面重建时调用，避免全局计时器保留旧页面引用。 */
    public void detachFocusTimer() {
        focusTimerManager.detach();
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
            if (result.getStatus() == AppResult.Status.LOADING) {
                return;
            }
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                actionResult.setValue(result);
                if (activeFocusSession != null && activeFocusSession.getCardId() == cardId) {
                    activeFocusSession = null;
                    focusTimerManager.clear();
                    focusTimerState.setValue(null);
                }
                loadTasks();
                return;
            }
            taskResult.setValue(AppResult.error(result.getMessage(), result.getThrowable()));
        });
    }

    public void startTask(long cardId) {
        taskRepository.startLearningCard(cardId, result -> {
            if (result.getStatus() == AppResult.Status.LOADING) {
                return;
            }
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                actionResult.setValue(result);
                loadTasks();
                return;
            }
            taskResult.setValue(AppResult.error(result.getMessage(), result.getThrowable()));
        });
    }

    public void completeTask(long cardId) {
        taskRepository.completeLearningCard(cardId, result -> {
            if (result.getStatus() == AppResult.Status.LOADING) {
                return;
            }
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                actionResult.setValue(result);
                if (activeFocusSession != null && activeFocusSession.getCardId() == cardId) {
                    activeFocusSession = null;
                    focusTimerManager.clear();
                    focusTimerState.setValue(null);
                }
                loadTasks();
                return;
            }
            taskResult.setValue(AppResult.error(result.getMessage(), result.getThrowable()));
        });
    }

    public void cancelTask(long cardId) {
        taskRepository.cancelLearningCard(cardId, result -> {
            if (result.getStatus() == AppResult.Status.LOADING) {
                return;
            }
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

    private void updateFocusState(AppResult<FocusSession> result, boolean shouldRefreshTasks) {
        if (result.getStatus() == AppResult.Status.SUCCESS && result.getData() != null) {
            activeFocusSession = result.getData();
            attachFocusTimer(activeFocusSession);
            focusResult.setValue(result);
            if (shouldRefreshTasks) {
                loadTasks();
            }
            return;
        }
        if (result.getStatus() == AppResult.Status.ERROR) {
            focusResult.setValue(result);
        }
    }

    private void attachFocusTimer(FocusSession session) {
        focusTimerManager.attach(session, new FocusTimerManager.Listener() {
            @Override
            public void onTimerStateChanged(FocusTimerState state) {
                focusTimerState.setValue(state);
            }

            @Override
            public void onTimerFinished(FocusSession finishedSession) {
                activeFocusSession = finishedSession;
                finishFocusSession(true);
            }
        });
    }

    private void publishFocusUnavailable() {
        focusResult.setValue(AppResult.error(
                FOCUS_SESSION_UNAVAILABLE,
                new IllegalStateException(FOCUS_SESSION_UNAVAILABLE)
        ));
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
