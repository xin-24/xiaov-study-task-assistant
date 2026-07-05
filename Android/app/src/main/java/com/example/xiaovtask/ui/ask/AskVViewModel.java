package com.example.xiaovtask.ui.ask;

import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AssistantResponseType;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.constant.ChatRole;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.ChatMessage;
import com.example.xiaovtask.model.DeleteCardResult;
import com.example.xiaovtask.model.FocusSession;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.PlanTaskResult;
import com.example.xiaovtask.model.ProactivePrompt;
import com.example.xiaovtask.model.SaveCardResult;
import com.example.xiaovtask.model.StudyDayPlan;
import com.example.xiaovtask.model.StudyPlanApplyResult;
import com.example.xiaovtask.model.TaskAction;
import com.example.xiaovtask.model.TaskExecutionPlan;
import com.example.xiaovtask.model.TaskFieldUpdate;
import com.example.xiaovtask.model.TaskSelectionRequest;
import com.example.xiaovtask.model.UpdateTaskResult;
import com.example.xiaovtask.repository.ChatRepository;
import com.example.xiaovtask.repository.FocusRepository;
import com.example.xiaovtask.repository.ProactivePromptRepository;
import com.example.xiaovtask.repository.TaskRepository;
import com.example.xiaovtask.service.ask.AskVService;
import com.example.xiaovtask.service.ask.ChatTaskCardFactory;
import com.example.xiaovtask.service.asr.AsrService;
import com.example.xiaovtask.service.asr.VoiceRecorder;
import com.example.xiaovtask.service.asr.VoiceRecordingSession;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class AskVViewModel {
    private final ChatRepository chatRepository;
    private final TaskRepository taskRepository;
    private final FocusRepository focusRepository;
    private final AskVService askVService;
    private final AsrService asrService;
    private final VoiceRecordingSession voiceRecordingSession;
    private final ProactivePromptRepository proactivePromptRepository;
    private final MutableLiveData<AppResult<List<ChatMessage>>> messageResult = new MutableLiveData<>();
    private final MutableLiveData<TaskAction> actionResult = new MutableLiveData<>();
    private final MutableLiveData<String> taskOperationResult = new MutableLiveData<>();
    private final MutableLiveData<PlanTaskResult> planExecutionResult = new MutableLiveData<>();
    private final MutableLiveData<SaveCardResult> createTaskResult = new MutableLiveData<>();
    private final MutableLiveData<FocusSession> focusSessionResult = new MutableLiveData<>();
    private final MutableLiveData<TaskSelectionRequest> taskSelectionRequest = new MutableLiveData<>();
    private final MutableLiveData<StudyPlanApplyResult> studyPlanResult = new MutableLiveData<>();
    private final MutableLiveData<UpdateTaskResult> updateTaskResult = new MutableLiveData<>();
    private final MutableLiveData<AppResult<ProactivePrompt>> proactivePromptResult = new MutableLiveData<>();
    private final MutableLiveData<AppResult<Uri>> voiceRecordingResult = new MutableLiveData<>();
    private final MutableLiveData<AppResult<String>> voiceTranscriptionResult = new MutableLiveData<>();
    private final Set<String> acceptedOperationIds = new HashSet<>();

    public AskVViewModel(
            ChatRepository chatRepository,
            TaskRepository taskRepository,
            FocusRepository focusRepository,
            AskVService askVService,
            ProactivePromptRepository proactivePromptRepository,
            AsrService asrService,
            VoiceRecorder voiceRecorder
    ) {
        this.chatRepository = chatRepository;
        this.taskRepository = taskRepository;
        this.focusRepository = focusRepository;
        this.askVService = askVService;
        this.proactivePromptRepository = proactivePromptRepository;
        this.asrService = asrService;
        voiceRecordingSession = new VoiceRecordingSession(voiceRecorder);
    }

    public LiveData<AppResult<List<ChatMessage>>> getMessageResult() {
        return messageResult;
    }

    public LiveData<TaskAction> getActionResult() {
        return actionResult;
    }

    public LiveData<String> getTaskOperationResult() {
        return taskOperationResult;
    }

    public LiveData<PlanTaskResult> getPlanExecutionResult() {
        return planExecutionResult;
    }

    public LiveData<SaveCardResult> getCreateTaskResult() {
        return createTaskResult;
    }

    public LiveData<FocusSession> getFocusSessionResult() {
        return focusSessionResult;
    }

    public LiveData<TaskSelectionRequest> getTaskSelectionRequest() {
        return taskSelectionRequest;
    }

    public LiveData<StudyPlanApplyResult> getStudyPlanResult() {
        return studyPlanResult;
    }

    public LiveData<UpdateTaskResult> getUpdateTaskResult() {
        return updateTaskResult;
    }

    public LiveData<AppResult<ProactivePrompt>> getProactivePromptResult() {
        return proactivePromptResult;
    }

    public LiveData<AppResult<Uri>> getVoiceRecordingResult() {
        return voiceRecordingResult;
    }

    public LiveData<AppResult<String>> getVoiceTranscriptionResult() {
        return voiceTranscriptionResult;
    }

    public void loadMessages() {
        chatRepository.getMessages(messageResult::setValue);
    }

    /** 仅展示临时关怀提示，不写入聊天记录。 */
    public void loadProactivePrompt() {
        proactivePromptRepository.getProactivePrompt(proactivePromptResult::setValue);
    }

    public void ask(String question) {
        if (question == null || question.trim().isEmpty()) {
            messageResult.setValue(AppResult.error("请输入问题", null));
            return;
        }
        chatRepository.ask(question, messageResult::setValue, this::handleActionProposal);
    }

    public void startVoiceRecording() {
        voiceRecordingSession.start(result -> {
            voiceRecordingResult.setValue(result);
            if (result.getStatus() == AppResult.Status.SUCCESS && result.getData() != null) {
                asrService.transcribe(result.getData(), voiceTranscriptionResult::setValue);
            }
        });
    }

    public void stopVoiceRecording() {
        voiceRecordingSession.stop();
    }

    public void cancelVoiceRecording() {
        voiceRecordingSession.cancel();
    }

    public boolean isRecording() {
        return voiceRecordingSession.isRecording();
    }

    private void handleActionProposal(AppResult<TaskAction> result) {
        if (result.getStatus() != AppResult.Status.SUCCESS || result.getData() == null) {
            return;
        }
        TaskAction action = result.getData();
        if (AssistantResponseType.PROPOSAL.equals(action.getResponseType())
                && action.isHasAction()
                && requiresConfirmation(action)) {
            prepareActionConfirmation(action);
        }
    }

    private void prepareActionConfirmation(TaskAction action) {
        if ("create_task".equals(action.getAction())
                || "plan_study_day".equals(action.getAction())
                || "replan_study_day".equals(action.getAction())) {
            actionResult.postValue(action);
            return;
        }
        taskRepository.getAllTasks(result -> {
            if (result.getStatus() != AppResult.Status.SUCCESS || result.getData() == null) {
                taskOperationResult.postValue("无法读取任务列表");
                return;
            }
            List<LearningActionCard> matches = findMatchingTasks(result.getData(), action);
            if (matches.size() == 1) {
                selectTaskForConfirmation(action, matches.get(0));
            } else if (matches.size() > 1) {
                taskSelectionRequest.postValue(new TaskSelectionRequest(action, matches));
            } else {
                taskOperationResult.postValue("未找到要操作的任务");
            }
        });
    }

    public void clearMessages() {
        chatRepository.clearMessages(messageResult::setValue);
    }

    public void rejectTaskAction(TaskAction action, String message) {
        releaseOperation(action);
        chatRepository.appendAssistantMessage(message, messageResult::postValue);
    }

    public void retryFailedMessage(long assistantMessageId) {
        chatRepository.retryFailedMessage(assistantMessageId, messageResult::setValue);
    }

    /**
     * 执行任务操作：根据 action 类型和 targetTask 匹配本地任务并执行。
     */
    public void executeTaskAction(TaskAction action) {
        if ("create_task".equals(action.getAction())) {
            if (!acceptOperation(action)) {
                return;
            }
            createTaskFromChat(action);
            return;
        }
        if ("plan_study_day".equals(action.getAction())
                || "replan_study_day".equals(action.getAction())) {
            if (!acceptOperation(action)) {
                return;
            }
            applyStudyDayPlan(action);
            return;
        }
        taskRepository.getAllTasks(result -> {
            if (result.getStatus() != AppResult.Status.SUCCESS || result.getData() == null) {
                taskOperationResult.postValue("无法读取任务列表");
                return;
            }
            List<LearningActionCard> matches = findMatchingTasks(result.getData(), action);
            if (matches.isEmpty()) {
                taskOperationResult.postValue("未找到包含「" + action.getTargetTask() + "」的任务");
                return;
            }
            if (matches.size() > 1) {
                taskSelectionRequest.postValue(new TaskSelectionRequest(action, matches));
                return;
            }
            executeResolvedAction(matches.get(0), action);
        });
    }

    public void confirmTaskSelection(TaskAction action, long taskId) {
        taskRepository.getAllTasks(result -> {
            if (result.getStatus() != AppResult.Status.SUCCESS || result.getData() == null) {
                taskOperationResult.postValue("无法读取任务列表");
                return;
            }
            for (LearningActionCard card : result.getData()) {
                if (card.getId() == taskId) {
                    selectTaskForConfirmation(action, card);
                    return;
                }
            }
            taskOperationResult.postValue("任务已不存在，请重新发起操作");
        });
    }

    private void selectTaskForConfirmation(TaskAction action, LearningActionCard card) {
        action.setTargetTaskId(card.getId());
        action.setTargetTask(card.getTitle());
        if (action.getExpectedUpdatedAt() <= 0L) {
            action.setExpectedUpdatedAt(card.getUpdatedAt());
        }
        actionResult.postValue(action);
    }

    private void executeResolvedAction(LearningActionCard task, TaskAction action) {
        if (!acceptOperation(action)) {
            return;
        }
        executeAction(task, action);
    }

    private boolean acceptOperation(TaskAction action) {
        String operationId = action.getOperationId();
        if (operationId == null || operationId.trim().isEmpty()) {
            return true;
        }
        if (!acceptedOperationIds.add(operationId)) {
            taskOperationResult.postValue("该操作已经提交，请勿重复确认");
            return false;
        }
        return true;
    }

    private void releaseOperation(TaskAction action) {
        if (action.getOperationId() != null) {
            acceptedOperationIds.remove(action.getOperationId());
        }
    }

    private void createTaskFromChat(TaskAction action) {
        LearningActionCard card = ChatTaskCardFactory.create(action, System.currentTimeMillis());
        if (card == null) {
            releaseOperation(action);
            taskOperationResult.postValue(AppConstants.ERROR_CHAT_CREATE_INVALID);
            return;
        }
        taskRepository.saveLearningCard(card, action.getOperationId(), result -> {
            if (result.getStatus() == AppResult.Status.LOADING) {
                return;
            }
            if (result.getStatus() == AppResult.Status.SUCCESS && result.getData() != null) {
                createTaskResult.postValue(result.getData());
                loadMessages();
                reportToolResult(action, "任务已创建，本地任务ID=" + result.getData().getCardId());
                return;
            }
            releaseOperation(action);
            taskOperationResult.postValue(AppConstants.ERROR_CHAT_CREATE_FAILED);
        });
    }

    private void executeAction(LearningActionCard task, TaskAction action) {
        switch (action.getAction()) {
            case "complete":
                taskRepository.completeLearningCard(
                        task.getId(), action.getExpectedUpdatedAt(), action.getOperationId(), r -> {
                    if (r.getStatus() == AppResult.Status.LOADING) {
                        return;
                    }
                    if (r.getStatus() == AppResult.Status.SUCCESS) {
                        taskOperationResult.postValue("已将「" + task.getTitle() + "」标记为完成");
                        loadMessages();
                        reportToolResult(action, "任务已标记完成");
                    } else {
                        releaseOperation(action);
                        taskOperationResult.postValue(r.getMessage() == null
                                ? "TASK_COMPLETE_FAILED"
                                : r.getMessage());
                    }
                });
                break;
            case "start":
                taskRepository.startLearningCard(
                        task.getId(), action.getExpectedUpdatedAt(), action.getOperationId(), r -> {
                    if (r.getStatus() == AppResult.Status.LOADING) {
                        return;
                    }
                    if (r.getStatus() == AppResult.Status.SUCCESS) {
                        taskOperationResult.postValue("已开始「" + task.getTitle() + "」");
                        loadMessages();
                        reportToolResult(action, "任务已进入进行中");
                    } else {
                        releaseOperation(action);
                        taskOperationResult.postValue("操作失败：" + r.getMessage());
                    }
                });
                break;
            case "cancel":
                taskRepository.cancelLearningCard(
                        task.getId(), action.getExpectedUpdatedAt(), action.getOperationId(), r -> {
                    if (r.getStatus() == AppResult.Status.LOADING) {
                        return;
                    }
                    if (r.getStatus() == AppResult.Status.SUCCESS) {
                        taskOperationResult.postValue("已取消「" + task.getTitle() + "」");
                        loadMessages();
                        reportToolResult(action, "任务已取消");
                    } else {
                        releaseOperation(action);
                        taskOperationResult.postValue("操作失败：" + r.getMessage());
                    }
                });
                break;
            case "delete":
                taskRepository.deleteLearningCard(
                        task.getId(), action.getExpectedUpdatedAt(), action.getOperationId(), r -> {
                    if (r.getStatus() == AppResult.Status.LOADING) {
                        return;
                    }
                    if (r.getStatus() == AppResult.Status.SUCCESS) {
                        taskOperationResult.postValue("已删除「" + task.getTitle() + "」");
                        loadMessages();
                        reportToolResult(action, "任务已删除");
                    } else {
                        releaseOperation(action);
                        taskOperationResult.postValue("操作失败：" + r.getMessage());
                    }
                });
                break;
            case "update_task":
                updateTaskField(task, action);
                break;
            case "plan_execution":
                applyExecutionPlan(task, action);
                break;
            case "start_focus":
                startFocusSession(task, action);
                break;
            default:
                taskOperationResult.postValue("暂不支持该操作");
                break;
        }
    }

    private void updateTaskField(LearningActionCard task, TaskAction action) {
        TaskFieldUpdate update = new TaskFieldUpdate(
                action.getField(),
                action.getValue(),
                action.getDeadline(),
                action.getEstimatedDurationMinutes(),
                action.getExpectedUpdatedAt()
        );
        taskRepository.updateTaskField(
                task.getId(), update, action.getOperationId(), result -> {
                    if (result.getStatus() == AppResult.Status.LOADING) {
                        return;
                    }
                    if (result.getStatus() == AppResult.Status.SUCCESS
                            && result.getData() != null) {
                        updateTaskResult.postValue(result.getData());
                        loadMessages();
                        reportToolResult(action, "任务字段已修改：" + action.getField());
                        return;
                    }
                    releaseOperation(action);
                    taskOperationResult.postValue(result.getMessage() == null
                            ? UpdateTaskResult.ERROR_FAILED
                            : result.getMessage());
                }
        );
    }

    private void applyExecutionPlan(LearningActionCard task, TaskAction action) {
        TaskExecutionPlan plan = new TaskExecutionPlan(
                action.getSubtasks(),
                action.getPlannedStart(),
                action.getFocusMinutes(),
                action.getReminderBeforeMinutes(),
                action.getExpectedUpdatedAt()
        );
        taskRepository.planTaskExecution(task.getId(), plan, action.getOperationId(), result -> {
            if (result.getStatus() == AppResult.Status.LOADING) {
                return;
            }
            if (result.getStatus() == AppResult.Status.SUCCESS && result.getData() != null) {
                planExecutionResult.postValue(result.getData());
                loadMessages();
                reportToolResult(action, "单任务执行计划已保存");
                return;
            }
            releaseOperation(action);
            taskOperationResult.postValue(result.getMessage() == null
                    ? PlanTaskResult.ERROR_APPLY_FAILED
                    : result.getMessage());
        });
    }

    private void applyStudyDayPlan(TaskAction action) {
        StudyDayPlan plan = new StudyDayPlan(
                action.getOperationId(), action.getAction(), action.getStudyPlanItems()
        );
        taskRepository.applyStudyDayPlan(plan, result -> {
            if (result.getStatus() == AppResult.Status.LOADING) {
                return;
            }
            if (result.getStatus() == AppResult.Status.SUCCESS && result.getData() != null) {
                studyPlanResult.postValue(result.getData());
                loadMessages();
                reportToolResult(action, "整日计划已保存，更新任务数="
                        + result.getData().getUpdatedTaskCount());
                return;
            }
            releaseOperation(action);
            taskOperationResult.postValue(result.getMessage() == null
                    ? StudyPlanApplyResult.ERROR_APPLY_FAILED
                    : result.getMessage());
        });
    }

    private void startFocusSession(LearningActionCard task, TaskAction action) {
        if (action.getFocusMinutes() < 5 || action.getFocusMinutes() > 180) {
            releaseOperation(action);
            taskOperationResult.postValue(AppConstants.ERROR_FOCUS_INVALID_DURATION);
            return;
        }
        focusRepository.startFocusSession(
                task.getId(),
                action.getFocusMinutes(),
                action.getExpectedUpdatedAt(),
                action.getOperationId(),
                result -> {
                    if (result.getStatus() == AppResult.Status.LOADING) {
                        return;
                    }
                    if (result.getStatus() == AppResult.Status.SUCCESS && result.getData() != null) {
                        focusSessionResult.postValue(result.getData());
                        reportToolResult(action, "专注计时已开始，时长="
                                + result.getData().getPlannedMinutes() + "分钟");
                        return;
                    }
                    releaseOperation(action);
                    taskOperationResult.postValue(result.getMessage() == null
                            ? AppConstants.ERROR_FOCUS_START_FAILED
                            : result.getMessage());
                }
        );
    }

    private void reportToolResult(TaskAction action, String executionResult) {
        long now = System.currentTimeMillis();
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(new ChatMessage(
                0L,
                ChatRole.SYSTEM,
                "你正在收到客户端工具的真实执行结果。只根据结果用一句简短中文告诉用户，不得编造。",
                now,
                now
        ));
        messages.add(new ChatMessage(
                0L,
                ChatRole.USER,
                "action=" + action.getAction()
                        + "; operation_id=" + action.getOperationId()
                        + "; target=" + action.getTargetTask()
                        + "; result=" + executionResult,
                now,
                now
        ));
        askVService.ask(messages, result -> {
            if (result.getStatus() == AppResult.Status.SUCCESS
                    && result.getData() != null
                    && !result.getData().trim().isEmpty()) {
                chatRepository.appendAssistantMessage(result.getData().trim(), messageResult::postValue);
            }
        });
    }

    /**
     * 查询类意图不会改动本地数据，直接由聊天回答即可。
     * 只有当前已实现且会改变任务状态的操作才需要二次确认。
     */
    private boolean requiresConfirmation(TaskAction action) {
        String actionType = action.getAction();
        return "complete".equals(actionType)
                || "start".equals(actionType)
                || "cancel".equals(actionType)
                || "delete".equals(actionType)
                || "update_task".equals(actionType)
                || "plan_execution".equals(actionType)
                || "create_task".equals(actionType)
                || "start_focus".equals(actionType)
                || "plan_study_day".equals(actionType)
                || "replan_study_day".equals(actionType);
    }

    private List<LearningActionCard> findMatchingTasks(
            List<LearningActionCard> tasks,
            TaskAction action
    ) {
        List<LearningActionCard> matches = new ArrayList<>();
        if (action.getTargetTaskId() > 0L) {
            for (LearningActionCard task : tasks) {
                if (task.getId() == action.getTargetTaskId()) {
                    matches.add(task);
                    return matches;
                }
            }
            return matches;
        }
        if (!action.getCandidateTaskIds().isEmpty()) {
            for (LearningActionCard task : tasks) {
                if (action.getCandidateTaskIds().contains(task.getId())) {
                    matches.add(task);
                }
            }
            return matches;
        }
        String keyword = action.getTargetTask();
        if (keyword == null || keyword.trim().isEmpty()) {
            return matches;
        }
        String lowerKeyword = keyword.toLowerCase(Locale.ROOT).trim();
        for (LearningActionCard task : tasks) {
            if (task.getTitle() != null
                    && task.getTitle().toLowerCase(Locale.ROOT).contains(lowerKeyword)) {
                matches.add(task);
            }
        }
        if (!matches.isEmpty()) {
            return matches;
        }
        for (LearningActionCard task : tasks) {
            if (task.getCourse() != null
                    && task.getCourse().toLowerCase(Locale.ROOT).contains(lowerKeyword)) {
                matches.add(task);
            }
        }
        return matches;
    }
}
