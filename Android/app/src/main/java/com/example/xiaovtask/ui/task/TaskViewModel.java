package com.example.xiaovtask.ui.task;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.DeleteCardResult;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.repository.TaskRepository;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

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

    public void addTestTask() {
        LearningActionCard card = createTestTask();
        taskRepository.saveLearningCard(card, result -> {
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                loadTasks();
                return;
            }
            taskResult.setValue(AppResult.error(result.getMessage(), result.getThrowable()));
        });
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

    private LearningActionCard createTestTask() {
        long now = System.currentTimeMillis();
        return new LearningActionCard(
                0L,
                "测试学习任务",
                "移动应用开发",
                createDeadlineMillis(2026, 6, 20, 18, 0),
                TaskStatus.TODO,
                now,
                now
        );
    }

    private long createDeadlineMillis(int year, int month, int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"), Locale.CHINA);
        calendar.set(Calendar.YEAR, year);
        calendar.set(Calendar.MONTH, month - 1);
        calendar.set(Calendar.DAY_OF_MONTH, day);
        calendar.set(Calendar.HOUR_OF_DAY, hour);
        calendar.set(Calendar.MINUTE, minute);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }
}
