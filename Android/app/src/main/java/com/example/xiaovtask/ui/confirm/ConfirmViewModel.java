package com.example.xiaovtask.ui.confirm;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.ReminderStatus;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.model.SaveCardResult;
import com.example.xiaovtask.model.SubTask;
import com.example.xiaovtask.repository.TaskRepository;

public class ConfirmViewModel {
    private static final long MINUTE_IN_MILLIS = 60L * 1000L;

    private final TaskRepository taskRepository;
    private final MutableLiveData<AppResult<SaveCardResult>> saveResult = new MutableLiveData<>();

    public ConfirmViewModel(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    public LiveData<AppResult<SaveCardResult>> getSaveResult() {
        return saveResult;
    }

    public void saveRecognitionResult(RecognitionResult result) {
        LearningActionCard card = buildCard(result);
        taskRepository.saveLearningCard(card, saveResult::setValue);
    }

    private LearningActionCard buildCard(RecognitionResult result) {
        long now = System.currentTimeMillis();
        LearningActionCard card = new LearningActionCard(
                0L,
                result.getTitle(),
                result.getSubject(),
                result.getDeadline(),
                TaskStatus.TODO,
                now,
                now
        );
        for (int i = 0; i < result.getSuggestedSubtasks().size(); i++) {
            card.getSubtasks().add(new SubTask(
                    0L,
                    0L,
                    result.getSuggestedSubtasks().get(i),
                    TaskStatus.TODO,
                    i
            ));
        }
        if (result.getReminderBeforeMinutes() > 0) {
            Reminder reminder = new Reminder();
            reminder.setTitle(result.getTitle());
            reminder.setRemindType("BEFORE_" + result.getReminderBeforeMinutes() + "_MINUTES");
            reminder.setRemindTime(result.getDeadline() - result.getReminderBeforeMinutes() * MINUTE_IN_MILLIS);
            reminder.setStatus(ReminderStatus.PENDING);
            card.getReminders().add(reminder);
        }
        return card;
    }
}
