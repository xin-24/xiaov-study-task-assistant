package com.example.xiaovtask.ui.confirm;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.ReminderStatus;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.PlanPreview;
import com.example.xiaovtask.model.PlanRequest;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.model.Reminder;
import com.example.xiaovtask.model.SaveCardResult;
import com.example.xiaovtask.model.SubTask;
import com.example.xiaovtask.model.TimeSlot;
import com.example.xiaovtask.repository.PlanningRepository;
import com.example.xiaovtask.repository.TaskRepository;

import org.json.JSONArray;

public class ConfirmViewModel {
    private static final long MINUTE_IN_MILLIS = 60L * 1000L;

    private final TaskRepository taskRepository;
    private final PlanningRepository planningRepository;
    private final MutableLiveData<AppResult<SaveCardResult>> saveResult = new MutableLiveData<>();
    private final MutableLiveData<AppResult<PlanPreview>> planPreviewResult = new MutableLiveData<>();

    public ConfirmViewModel(TaskRepository taskRepository, PlanningRepository planningRepository) {
        this.taskRepository = taskRepository;
        this.planningRepository = planningRepository;
    }

    public LiveData<AppResult<SaveCardResult>> getSaveResult() {
        return saveResult;
    }

    public LiveData<AppResult<PlanPreview>> getPlanPreviewResult() {
        return planPreviewResult;
    }

    public void previewPlan(long deadline, int durationMinutes, Long preferredStartTime) {
        planningRepository.previewPlan(
                new PlanRequest(deadline, durationMinutes, preferredStartTime),
                planPreviewResult::setValue
        );
    }

    public void saveRecognitionResult(
            RecognitionResult result,
            int durationMinutes,
            TimeSlot plannedSlot,
            boolean addPlanStartReminder
    ) {
        LearningActionCard card = buildCard(
                result,
                durationMinutes,
                plannedSlot,
                addPlanStartReminder
        );
        taskRepository.saveLearningCard(card, saveResult::setValue);
    }

    private LearningActionCard buildCard(
            RecognitionResult result,
            int durationMinutes,
            TimeSlot plannedSlot,
            boolean addPlanStartReminder
    ) {
        long now = System.currentTimeMillis();
        long latestStartTime = calculateLatestStartTime(result);
        String materialsJson = buildMaterialsJson(result);
        LearningActionCard card = new LearningActionCard(
                0L,
                result.getTitle(),
                result.getSubject(),
                latestStartTime,
                result.getDeadline(),
                TaskStatus.TODO,
                result.getSourceType(),
                result.getEvidenceText(),
                result.getAiInference(),
                result.getSubmitEntry(),
                buildClarificationNotes(result),
                result.getConfidenceJson(),
                materialsJson,
                result.getUrgency() != null ? result.getUrgency() : "normal",
                now,
                now,
                durationMinutes,
                plannedSlot == null ? null : plannedSlot.getStartMillis(),
                plannedSlot == null ? null : plannedSlot.getEndMillis(),
                null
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
        buildReminderChain(card, result, addPlanStartReminder);
        return card;
    }

    private long calculateLatestStartTime(RecognitionResult result) {
        if (result.getReminderBeforeMinutes() <= 0) {
            return result.getDeadline();
        }
        long latestStartTime = result.getDeadline() - result.getReminderBeforeMinutes() * MINUTE_IN_MILLIS;
        return Math.max(System.currentTimeMillis(), latestStartTime);
    }

    private String buildClarificationNotes(RecognitionResult result) {
        StringBuilder builder = new StringBuilder();
        for (String question : result.getClarificationQuestions()) {
            if (question == null || question.trim().isEmpty()) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append("；");
            }
            builder.append(question.trim());
        }
        return builder.toString();
    }

    private String buildMaterialsJson(RecognitionResult result) {
        if (result.getMaterials() == null || result.getMaterials().isEmpty()) {
            return "";
        }
        return new JSONArray(result.getMaterials()).toString();
    }

    /**
     * 构建多级提醒链：
     * 1. 用户自定义提醒时间（如有）
     * 2. DDL前1天
     * 3. DDL前2小时
     * 4. DDL到点提醒
     * 跳过已过去的提醒时间。
     */
    private void buildReminderChain(
            LearningActionCard card,
            RecognitionResult result,
            boolean addPlanStartReminder
    ) {
        long now = System.currentTimeMillis();
        long deadline = result.getDeadline();
        String title = result.getTitle();

        // 添加用户自定义提醒
        int userMinutes = result.getReminderBeforeMinutes();
        if (userMinutes > 0 && userMinutes != 1440 && userMinutes != 120) {
            long remindTime = deadline - userMinutes * MINUTE_IN_MILLIS;
            if (remindTime > now) {
                Reminder reminder = new Reminder();
                reminder.setTitle(title);
                reminder.setRemindType("BEFORE_" + userMinutes + "_MINUTES");
                reminder.setRemindTime(remindTime);
                reminder.setStatus(ReminderStatus.PENDING);
                card.getReminders().add(reminder);
            }
        }

        // 添加DDL前1天提醒
        long before1440Time = deadline - 1440 * MINUTE_IN_MILLIS;
        if (before1440Time > now) {
            Reminder reminder = new Reminder();
            reminder.setTitle(title);
            reminder.setRemindType("BEFORE_1440_MINUTES");
            reminder.setRemindTime(before1440Time);
            reminder.setStatus(ReminderStatus.PENDING);
            card.getReminders().add(reminder);
        }

        // 添加DDL前2小时提醒
        long before120Time = deadline - 120 * MINUTE_IN_MILLIS;
        if (before120Time > now) {
            Reminder reminder = new Reminder();
            reminder.setTitle(title);
            reminder.setRemindType("BEFORE_120_MINUTES");
            reminder.setRemindTime(before120Time);
            reminder.setStatus(ReminderStatus.PENDING);
            card.getReminders().add(reminder);
        }

        // 如果DDL已临近（24小时内）且没有生成任何提醒，添加DDL前30分钟提醒
        if (card.getReminders().isEmpty() && deadline - now <= 24 * 60 * MINUTE_IN_MILLIS) {
            long before30Time = deadline - 30 * MINUTE_IN_MILLIS;
            if (before30Time > now) {
                Reminder reminder = new Reminder();
                reminder.setTitle(title);
                reminder.setRemindType("BEFORE_30_MINUTES");
                reminder.setRemindTime(before30Time);
                reminder.setStatus(ReminderStatus.PENDING);
                card.getReminders().add(reminder);
            }
        }

        // 无论是否存在提前提醒，到DDL时都必须给用户一次最终提示。
        if (deadline > now) {
            Reminder deadlineReminder = new Reminder();
            deadlineReminder.setTitle(title);
            deadlineReminder.setRemindType("AT_DEADLINE");
            deadlineReminder.setRemindTime(deadline);
            deadlineReminder.setStatus(ReminderStatus.PENDING);
            card.getReminders().add(deadlineReminder);
        }

        if (addPlanStartReminder
                && card.getPlannedStartTime() != null
                && card.getPlannedStartTime() > now) {
            Reminder reminder = new Reminder();
            reminder.setTitle(title);
            reminder.setRemindType("PLAN_START");
            reminder.setRemindTime(card.getPlannedStartTime());
            reminder.setStatus(ReminderStatus.PENDING);
            card.getReminders().add(reminder);
        }
    }
}
