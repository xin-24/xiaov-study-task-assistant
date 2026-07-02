package com.example.xiaovtask.ui.ask;

import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.ChatMessage;
import com.example.xiaovtask.model.DeleteCardResult;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.ProactivePrompt;
import com.example.xiaovtask.model.TaskAction;
import com.example.xiaovtask.repository.ChatRepository;
import com.example.xiaovtask.repository.ProactivePromptRepository;
import com.example.xiaovtask.repository.TaskRepository;
import com.example.xiaovtask.service.ask.AskVService;
import com.example.xiaovtask.service.asr.AsrService;
import com.example.xiaovtask.service.asr.VoiceRecorder;
import com.example.xiaovtask.service.asr.VoiceRecordingSession;

import java.util.List;

public class AskVViewModel {
    private static final String[] TASK_ACTION_KEYWORDS = {
            "标记为完成", "做完了", "完成了", "提交了", "交了",
            "开始做", "开始学", "取消", "不做了", "删除", "删掉"
    };
    private final ChatRepository chatRepository;
    private final TaskRepository taskRepository;
    private final AskVService askVService;
    private final AsrService asrService;
    private final VoiceRecordingSession voiceRecordingSession;
    private final ProactivePromptRepository proactivePromptRepository;
    private final MutableLiveData<AppResult<List<ChatMessage>>> messageResult = new MutableLiveData<>();
    private final MutableLiveData<TaskAction> actionResult = new MutableLiveData<>();
    private final MutableLiveData<String> taskOperationResult = new MutableLiveData<>();
    private final MutableLiveData<AppResult<ProactivePrompt>> proactivePromptResult = new MutableLiveData<>();
    private final MutableLiveData<AppResult<Uri>> voiceRecordingResult = new MutableLiveData<>();
    private final MutableLiveData<AppResult<String>> voiceTranscriptionResult = new MutableLiveData<>();

    public AskVViewModel(
            ChatRepository chatRepository,
            TaskRepository taskRepository,
            AskVService askVService,
            ProactivePromptRepository proactivePromptRepository,
            AsrService asrService,
            VoiceRecorder voiceRecorder
    ) {
        this.chatRepository = chatRepository;
        this.taskRepository = taskRepository;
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
        chatRepository.ask(question, messageResult::setValue);
        if (!shouldParseTaskAction(question)) {
            return;
        }
        // 只有可能改变任务状态时才调用模型解析，普通问答不产生第二次网络请求。
        askVService.parseAction(question, result -> {
            if (result.getStatus() == AppResult.Status.SUCCESS && result.getData() != null) {
                TaskAction action = result.getData();
                if (action.isHasAction()
                        && action.getConfidence() >= 0.7
                        && requiresConfirmation(action)) {
                    actionResult.postValue(action);
                }
            }
        });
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

    static boolean shouldParseTaskAction(String question) {
        if (question == null) {
            return false;
        }
        String normalizedQuestion = question.trim();
        for (String keyword : TASK_ACTION_KEYWORDS) {
            if (normalizedQuestion.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    public void clearMessages() {
        chatRepository.clearMessages(messageResult::setValue);
    }

    public void retryFailedMessage(long assistantMessageId) {
        chatRepository.retryFailedMessage(assistantMessageId, messageResult::setValue);
    }

    /**
     * 执行任务操作：根据 action 类型和 targetTask 匹配本地任务并执行。
     */
    public void executeTaskAction(TaskAction action) {
        taskRepository.getAllTasks(result -> {
            if (result.getStatus() != AppResult.Status.SUCCESS || result.getData() == null) {
                taskOperationResult.postValue("无法读取任务列表");
                return;
            }
            LearningActionCard matchedTask = findMatchingTask(result.getData(), action.getTargetTask());
            if (matchedTask == null) {
                taskOperationResult.postValue("未找到包含「" + action.getTargetTask() + "」的任务");
                return;
            }
            executeAction(matchedTask, action);
        });
    }

    private void executeAction(LearningActionCard task, TaskAction action) {
        switch (action.getAction()) {
            case "complete":
                taskRepository.completeLearningCard(task.getId(), r -> {
                    if (r.getStatus() == AppResult.Status.LOADING) {
                        return;
                    }
                    if (r.getStatus() == AppResult.Status.SUCCESS) {
                        taskOperationResult.postValue("已将「" + task.getTitle() + "」标记为完成");
                        loadMessages();
                    } else {
                        taskOperationResult.postValue("TASK_COMPLETE_FAILED");
                    }
                });
                break;
            case "start":
                taskRepository.startLearningCard(task.getId(), r -> {
                    if (r.getStatus() == AppResult.Status.LOADING) {
                        return;
                    }
                    if (r.getStatus() == AppResult.Status.SUCCESS) {
                        taskOperationResult.postValue("已开始「" + task.getTitle() + "」");
                        loadMessages();
                    } else {
                        taskOperationResult.postValue("操作失败：" + r.getMessage());
                    }
                });
                break;
            case "cancel":
                taskRepository.cancelLearningCard(task.getId(), r -> {
                    if (r.getStatus() == AppResult.Status.LOADING) {
                        return;
                    }
                    if (r.getStatus() == AppResult.Status.SUCCESS) {
                        taskOperationResult.postValue("已取消「" + task.getTitle() + "」");
                        loadMessages();
                    } else {
                        taskOperationResult.postValue("操作失败：" + r.getMessage());
                    }
                });
                break;
            case "delete":
                taskRepository.deleteLearningCard(task.getId(), r -> {
                    if (r.getStatus() == AppResult.Status.LOADING) {
                        return;
                    }
                    if (r.getStatus() == AppResult.Status.SUCCESS) {
                        taskOperationResult.postValue("已删除「" + task.getTitle() + "」");
                        loadMessages();
                    } else {
                        taskOperationResult.postValue("操作失败：" + r.getMessage());
                    }
                });
                break;
            default:
                taskOperationResult.postValue("暂不支持该操作");
                break;
        }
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
                || "delete".equals(actionType);
    }

    private LearningActionCard findMatchingTask(List<LearningActionCard> tasks, String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return null;
        }
        String lowerKeyword = keyword.toLowerCase().trim();
        // 精确匹配标题
        for (LearningActionCard task : tasks) {
            if (task.getTitle().toLowerCase().contains(lowerKeyword)) {
                return task;
            }
        }
        // 模糊匹配课程
        for (LearningActionCard task : tasks) {
            if (task.getCourse() != null && task.getCourse().toLowerCase().contains(lowerKeyword)) {
                return task;
            }
        }
        return null;
    }
}
