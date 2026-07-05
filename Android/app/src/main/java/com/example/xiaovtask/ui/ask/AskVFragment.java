package com.example.xiaovtask.ui.ask;

import android.Manifest;
import android.annotation.SuppressLint;
import android.animation.Animator;
import android.app.AlertDialog;
import android.app.Fragment;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.lifecycle.Observer;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.constant.TaskMatchType;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.ChatMessage;
import com.example.xiaovtask.model.FocusSession;
import com.example.xiaovtask.model.PlanTaskResult;
import com.example.xiaovtask.model.ProactivePrompt;
import com.example.xiaovtask.model.SaveCardResult;
import com.example.xiaovtask.model.StudyPlanApplyResult;
import com.example.xiaovtask.model.StudyPlanItem;
import com.example.xiaovtask.model.TaskAction;
import com.example.xiaovtask.model.TaskSelectionRequest;
import com.example.xiaovtask.model.TaskFieldUpdate;
import com.example.xiaovtask.model.UpdateTaskResult;
import com.example.xiaovtask.ui.HoldToTalkTouchController;
import com.example.xiaovtask.ui.main.MainActivity;
import com.example.xiaovtask.util.LoadingAnimationUtil;
import com.example.xiaovtask.util.ProactivePromptTextFormatter;
import com.google.android.material.button.MaterialButton;

import java.util.List;

@SuppressWarnings("deprecation")
public class AskVFragment extends Fragment {
    private RecyclerView messageRecyclerView;
    private TextView emptyText;
    private TextView emptyTitleText;
    private View emptyState;
    private View loadingState;
    private Button emptyActionButton;
    private EditText questionEditText;
    private ProgressBar progressBar;
    private Button sendButton;
    private Button clearButton;
    private MaterialButton voiceInputButton;
    private TextView voiceStatusText;
    private LinearLayout proactivePromptBlock;
    private TextView proactivePromptText;
    private ChatMessageAdapter messageAdapter;
    private AskVViewModel viewModel;
    private Observer<AppResult<List<ChatMessage>>> messageObserver;
    private Observer<TaskAction> actionObserver;
    private Observer<String> taskOperationObserver;
    private Observer<PlanTaskResult> planExecutionObserver;
    private Observer<SaveCardResult> createTaskObserver;
    private Observer<FocusSession> focusSessionObserver;
    private Observer<TaskSelectionRequest> taskSelectionObserver;
    private Observer<StudyPlanApplyResult> studyPlanObserver;
    private Observer<UpdateTaskResult> updateTaskObserver;
    private Observer<AppResult<ProactivePrompt>> proactivePromptObserver;
    private Observer<AppResult<Uri>> voiceRecordingObserver;
    private Observer<AppResult<String>> voiceTranscriptionObserver;
    private boolean chatBusy;
    private boolean hasMessages;
    private boolean voiceBusy;
    private boolean voiceHoldActive;
    private boolean voiceCancelPending;
    private boolean autoScrollToLatestEnabled = true;
    private boolean userScrollInProgress;
    private HoldToTalkTouchController holdToTalkController;
    private Animator loadingAnimator;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_ask_v, container, false);
        bindViews(view);
        setupMessages();
        setupViewModel();
        sendButton.setOnClickListener(button -> sendQuestion());
        questionEditText.setOnEditorActionListener((textView, actionId, event) -> {
            if (actionId != EditorInfo.IME_ACTION_SEND) {
                return false;
            }
            sendQuestion();
            return true;
        });
        clearButton.setOnClickListener(button -> showClearDialog());
        setupHoldToTalk();
        emptyActionButton.setOnClickListener(button -> applySuggestedQuestion());
        viewModel.loadMessages();
        viewModel.loadProactivePrompt();
        return view;
    }

    @Override
    public void onDestroyView() {
        if (holdToTalkController != null) {
            holdToTalkController.reset();
        }
        if (viewModel != null) {
            viewModel.cancelVoiceRecording();
        }
        if (viewModel != null && messageObserver != null) {
            viewModel.getMessageResult().removeObserver(messageObserver);
        }
        if (viewModel != null && actionObserver != null) {
            viewModel.getActionResult().removeObserver(actionObserver);
        }
        if (viewModel != null && taskOperationObserver != null) {
            viewModel.getTaskOperationResult().removeObserver(taskOperationObserver);
        }
        if (viewModel != null && planExecutionObserver != null) {
            viewModel.getPlanExecutionResult().removeObserver(planExecutionObserver);
        }
        if (viewModel != null && createTaskObserver != null) {
            viewModel.getCreateTaskResult().removeObserver(createTaskObserver);
        }
        if (viewModel != null && focusSessionObserver != null) {
            viewModel.getFocusSessionResult().removeObserver(focusSessionObserver);
        }
        if (viewModel != null && taskSelectionObserver != null) {
            viewModel.getTaskSelectionRequest().removeObserver(taskSelectionObserver);
        }
        if (viewModel != null && studyPlanObserver != null) {
            viewModel.getStudyPlanResult().removeObserver(studyPlanObserver);
        }
        if (viewModel != null && updateTaskObserver != null) {
            viewModel.getUpdateTaskResult().removeObserver(updateTaskObserver);
        }
        if (viewModel != null && proactivePromptObserver != null) {
            viewModel.getProactivePromptResult().removeObserver(proactivePromptObserver);
        }
        if (viewModel != null && voiceRecordingObserver != null) {
            viewModel.getVoiceRecordingResult().removeObserver(voiceRecordingObserver);
        }
        if (viewModel != null && voiceTranscriptionObserver != null) {
            viewModel.getVoiceTranscriptionResult().removeObserver(voiceTranscriptionObserver);
        }
        if (messageAdapter != null) {
            messageAdapter.release();
        }
        stopLoadingAnimation();
        super.onDestroyView();
    }

    private void bindViews(View view) {
        messageRecyclerView = view.findViewById(R.id.askMessageRecyclerView);
        emptyText = view.findViewById(R.id.askEmptyText);
        emptyTitleText = view.findViewById(R.id.askEmptyTitleText);
        emptyState = view.findViewById(R.id.askEmptyState);
        loadingState = view.findViewById(R.id.askLoadingState);
        emptyActionButton = view.findViewById(R.id.askEmptyActionButton);
        questionEditText = view.findViewById(R.id.askQuestionEditText);
        progressBar = view.findViewById(R.id.askProgressBar);
        sendButton = view.findViewById(R.id.askSendButton);
        clearButton = view.findViewById(R.id.askClearButton);
        voiceInputButton = view.findViewById(R.id.askVoiceInputButton);
        voiceStatusText = view.findViewById(R.id.askVoiceStatusText);
        proactivePromptBlock = view.findViewById(R.id.askProactivePromptBlock);
        proactivePromptText = view.findViewById(R.id.askProactivePromptText);
    }

    private void setupMessages() {
        messageAdapter = new ChatMessageAdapter(
                this::retryFailedMessage,
                this::scrollToLatestMessage
        );
        LinearLayoutManager layoutManager = new LinearLayoutManager(getActivity());
        layoutManager.setStackFromEnd(true);
        messageRecyclerView.setLayoutManager(layoutManager);
        messageRecyclerView.setAdapter(messageAdapter);
        messageRecyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    userScrollInProgress = true;
                    autoScrollToLatestEnabled = false;
                    return;
                }
                if (newState == RecyclerView.SCROLL_STATE_IDLE && userScrollInProgress) {
                    autoScrollToLatestEnabled = !recyclerView.canScrollVertically(1);
                    userScrollInProgress = false;
                }
            }
        });
    }

    private void setupViewModel() {
        viewModel = new AskVViewModel(
                ServiceLocator.provideChatRepository(),
                ServiceLocator.provideTaskRepository(),
                ServiceLocator.provideFocusRepository(),
                ServiceLocator.provideAskVService(),
                ServiceLocator.provideProactivePromptRepository(),
                ServiceLocator.provideAsrService(),
                ServiceLocator.provideVoiceRecorder()
        );
        messageObserver = this::renderMessages;
        viewModel.getMessageResult().observeForever(messageObserver);
        actionObserver = this::showActionConfirmation;
        viewModel.getActionResult().observeForever(actionObserver);
        taskOperationObserver = this::showTaskOperationResult;
        viewModel.getTaskOperationResult().observeForever(taskOperationObserver);
        planExecutionObserver = this::renderPlanExecutionResult;
        viewModel.getPlanExecutionResult().observeForever(planExecutionObserver);
        createTaskObserver = this::renderCreateTaskResult;
        viewModel.getCreateTaskResult().observeForever(createTaskObserver);
        focusSessionObserver = this::renderFocusSessionResult;
        viewModel.getFocusSessionResult().observeForever(focusSessionObserver);
        taskSelectionObserver = this::showTaskSelection;
        viewModel.getTaskSelectionRequest().observeForever(taskSelectionObserver);
        studyPlanObserver = this::renderStudyPlanResult;
        viewModel.getStudyPlanResult().observeForever(studyPlanObserver);
        updateTaskObserver = this::renderUpdateTaskResult;
        viewModel.getUpdateTaskResult().observeForever(updateTaskObserver);
        proactivePromptObserver = this::renderProactivePrompt;
        viewModel.getProactivePromptResult().observeForever(proactivePromptObserver);
        voiceRecordingObserver = this::renderVoiceRecordingResult;
        viewModel.getVoiceRecordingResult().observeForever(voiceRecordingObserver);
        voiceTranscriptionObserver = this::renderVoiceTranscriptionResult;
        viewModel.getVoiceTranscriptionResult().observeForever(voiceTranscriptionObserver);
    }

    private void sendQuestion() {
        String question = questionEditText.getText().toString().trim();
        if (question.isEmpty()) {
            questionEditText.setError(getString(R.string.ask_empty_question));
            return;
        }
        resumeAutoScrollToLatest();
        questionEditText.setText("");
        viewModel.ask(question);
    }

    private void retryFailedMessage(long assistantMessageId) {
        resumeAutoScrollToLatest();
        viewModel.retryFailedMessage(assistantMessageId);
    }

    private void showClearDialog() {
        if (getActivity() == null) {
            return;
        }
        new AlertDialog.Builder(getActivity())
                .setTitle(R.string.ask_clear_title)
                .setMessage(R.string.ask_clear_message)
                .setNegativeButton(R.string.ask_clear_cancel, null)
                .setPositiveButton(R.string.ask_clear_confirm, (dialog, which) -> viewModel.clearMessages())
                .show();
    }

    private void renderMessages(AppResult<List<ChatMessage>> result) {
        if (result.getStatus() == AppResult.Status.LOADING) {
            showLoading();
            return;
        }
        if (result.getStatus() == AppResult.Status.STREAMING) {
            showMessages(result.getData(), true);
            return;
        }
        if (result.getStatus() == AppResult.Status.SUCCESS) {
            showMessages(result.getData(), false);
            return;
        }
        if (result.getStatus() == AppResult.Status.EMPTY) {
            showEmpty(result.getMessage());
            return;
        }
        showError(result.getMessage());
    }

    private void showLoading() {
        chatBusy = true;
        updateComposerControls();
        if (!hasMessages) {
            messageRecyclerView.setVisibility(View.GONE);
            emptyState.setVisibility(View.GONE);
            loadingState.setVisibility(View.VISIBLE);
            if (loadingAnimator == null) {
                loadingAnimator = LoadingAnimationUtil.startPulse(loadingState);
            }
        }
    }

    private void showMessages(List<ChatMessage> messages, boolean streaming) {
        chatBusy = streaming;
        hasMessages = true;
        updateComposerControls();
        stopLoadingAnimation();
        loadingState.setVisibility(View.GONE);
        emptyState.setVisibility(View.GONE);
        messageRecyclerView.setVisibility(View.VISIBLE);
        if (streaming) {
            messageAdapter.submitStreamingMessages(messages);
        } else {
            messageAdapter.submitCompletedMessages(messages);
        }
        scrollToLatestMessage();
    }

    private void showEmpty(String message) {
        chatBusy = false;
        hasMessages = false;
        updateComposerControls();
        stopLoadingAnimation();
        loadingState.setVisibility(View.GONE);
        messageRecyclerView.setVisibility(View.GONE);
        emptyState.setVisibility(View.VISIBLE);
        emptyTitleText.setText(R.string.ask_empty_title);
        messageAdapter.submitMessages(null);
        emptyText.setText(message == null ? getString(R.string.ask_empty_message) : message);
        emptyActionButton.setText(R.string.ask_empty_action);
        emptyActionButton.setOnClickListener(button -> applySuggestedQuestion());
    }

    private void showError(String message) {
        chatBusy = false;
        updateComposerControls();
        if (!hasMessages) {
            stopLoadingAnimation();
            loadingState.setVisibility(View.GONE);
            messageRecyclerView.setVisibility(View.GONE);
            emptyState.setVisibility(View.VISIBLE);
            emptyTitleText.setText(R.string.ask_error_title);
            emptyText.setText(message == null ? getString(R.string.ask_error) : message);
            emptyActionButton.setText(R.string.common_retry);
            emptyActionButton.setOnClickListener(button -> viewModel.loadMessages());
            return;
        }
        Toast.makeText(
                getActivity(),
                message == null ? getString(R.string.ask_error) : message,
                Toast.LENGTH_SHORT
        ).show();
    }

    private void applySuggestedQuestion() {
        questionEditText.setText(R.string.ask_empty_suggestion);
        questionEditText.setSelection(questionEditText.length());
        questionEditText.requestFocus();
    }

    private void stopLoadingAnimation() {
        LoadingAnimationUtil.stopPulse(loadingAnimator, loadingState);
        loadingAnimator = null;
    }

    private void scrollToLatestMessage() {
        if (!autoScrollToLatestEnabled) {
            return;
        }
        messageRecyclerView.post(() -> {
            if (!autoScrollToLatestEnabled) {
                return;
            }
            int itemCount = messageAdapter.getItemCount();
            if (itemCount > 0) {
                messageRecyclerView.scrollToPosition(itemCount - 1);
            }
        });
    }

    private void resumeAutoScrollToLatest() {
        autoScrollToLatestEnabled = true;
        scrollToLatestMessage();
    }

    private void showActionConfirmation(TaskAction action) {
        if (getActivity() == null) {
            return;
        }
        if ("create_task".equals(action.getAction())) {
            showCreateTaskConfirmation(action);
            return;
        }
        if ("start_focus".equals(action.getAction())) {
            showFocusSessionConfirmation(action);
            return;
        }
        if ("plan_execution".equals(action.getAction())) {
            showPlanExecutionConfirmation(action);
            return;
        }
        if ("update_task".equals(action.getAction())) {
            showUpdateTaskConfirmation(action);
            return;
        }
        if ("plan_study_day".equals(action.getAction())
                || "replan_study_day".equals(action.getAction())) {
            showStudyDayPlanConfirmation(action);
            return;
        }
        String actionLabel = getActionLabel(action.getAction());
        String target = action.getTargetTask();
        String message = target.isEmpty()
                ? action.getReply()
                : getString(R.string.ask_action_confirmation_format, actionLabel, target, action.getReply());
        message = appendMatchEvidence(message, action);

        new AlertDialog.Builder(getActivity())
                .setTitle(R.string.ask_action_confirmation_title)
                .setMessage(message)
                .setNegativeButton(R.string.common_cancel, (dialog, which) -> rejectProposal(action))
                .setNeutralButton(R.string.ask_action_adjust, (dialog, which) -> prepareAdjustment(action))
                .setPositiveButton(R.string.ask_action_confirmation_execute, (dialog, which) -> {
                    viewModel.executeTaskAction(action);
                })
                .show();
    }

    private void showStudyDayPlanConfirmation(TaskAction action) {
        StringBuilder timeline = new StringBuilder();
        for (StudyPlanItem item : action.getStudyPlanItems()) {
            if (timeline.length() > 0) {
                timeline.append("\n\n");
            }
            String start = DateFormat.format(
                    getString(R.string.ask_plan_time_pattern), item.getPlannedStart()
            ).toString();
            String end = DateFormat.format(
                    getString(R.string.ask_plan_time_pattern), item.getPlannedEnd()
            ).toString();
            timeline.append(getString(
                    R.string.ask_study_plan_item_format,
                    start, end, item.getTaskTitle(), item.getFocusMinutes()
            ));
            if (item.getRemainingMinutes() > 0) {
                timeline.append('\n').append(getString(
                        R.string.ask_study_plan_workload_format,
                        item.getAllocatedMinutes(), item.getRemainingMinutes()
                ));
            }
            String reasons = formatPlanReasons(item.getReasonCodes());
            if (!reasons.isEmpty()) {
                timeline.append('\n').append(getString(
                        R.string.ask_study_plan_reason_format, reasons
                ));
            }
        }
        timeline.append("\n\n").append(formatCoverage(action));
        int title = "replan_study_day".equals(action.getAction())
                ? R.string.ask_replan_confirmation_title
                : R.string.ask_study_plan_confirmation_title;
        String message = appendMatchEvidence(timeline.toString(), action);
        new AlertDialog.Builder(getActivity())
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(R.string.common_cancel, (dialog, which) -> rejectProposal(action))
                .setNeutralButton(R.string.ask_action_adjust, (dialog, which) -> prepareAdjustment(action))
                .setPositiveButton(R.string.ask_study_plan_confirmation_execute, (dialog, which) ->
                        viewModel.executeTaskAction(action)
                )
                .show();
    }

    private void showUpdateTaskConfirmation(TaskAction action) {
        String message = getString(
                R.string.ask_update_task_confirmation_format,
                action.getTargetTask(),
                getUpdateFieldLabel(action.getField()),
                action.getPreviousValue(),
                action.getValue()
        );
        message = appendMatchEvidence(message, action);
        new AlertDialog.Builder(getActivity())
                .setTitle(R.string.ask_update_task_confirmation_title)
                .setMessage(message)
                .setNegativeButton(R.string.common_cancel, (dialog, which) -> rejectProposal(action))
                .setNeutralButton(R.string.ask_action_adjust, (dialog, which) -> prepareAdjustment(action))
                .setPositiveButton(R.string.ask_action_confirmation_execute, (dialog, which) ->
                        viewModel.executeTaskAction(action)
                )
                .show();
    }

    private String getUpdateFieldLabel(String field) {
        if (TaskFieldUpdate.FIELD_TITLE.equals(field)) {
            return getString(R.string.ask_update_field_title);
        }
        if (TaskFieldUpdate.FIELD_COURSE.equals(field)) {
            return getString(R.string.ask_update_field_course);
        }
        if (TaskFieldUpdate.FIELD_DEADLINE.equals(field)) {
            return getString(R.string.ask_update_field_deadline);
        }
        if (TaskFieldUpdate.FIELD_ESTIMATED_DURATION.equals(field)) {
            return getString(R.string.ask_update_field_duration);
        }
        return getString(R.string.ask_update_field_unknown);
    }

    private void showTaskSelection(TaskSelectionRequest request) {
        if (request == null || getActivity() == null || request.getCandidates().isEmpty()) {
            return;
        }
        String[] labels = new String[request.getCandidates().size()];
        for (int i = 0; i < request.getCandidates().size(); i++) {
            labels[i] = getString(
                    R.string.ask_task_candidate_format,
                    request.getCandidates().get(i).getTitle(),
                    request.getCandidates().get(i).getCourse()
            );
        }
        new AlertDialog.Builder(getActivity())
                .setTitle(R.string.ask_task_selection_title)
                .setItems(labels, (dialog, which) -> viewModel.confirmTaskSelection(
                        request.getAction(), request.getCandidates().get(which).getId()
                ))
                .setNegativeButton(R.string.common_cancel, (dialog, which) ->
                        rejectProposal(request.getAction()))
                .show();
    }

    private void showCreateTaskConfirmation(TaskAction action) {
        String deadline = DateFormat.format(
                getString(R.string.ask_plan_time_pattern),
                action.getDeadline()
        ).toString();
        String course = action.getCourse() == null || action.getCourse().trim().isEmpty()
                ? getString(R.string.ask_create_task_course_unknown)
                : action.getCourse().trim();
        String message = getString(
                R.string.ask_create_task_confirmation_format,
                action.getTargetTask(),
                course,
                deadline,
                action.getEstimatedDurationMinutes(),
                action.getReminderBeforeMinutes(),
                formatPlanSubtasks(action.getSubtasks())
        );
        new AlertDialog.Builder(getActivity())
                .setTitle(R.string.ask_create_task_confirmation_title)
                .setMessage(message)
                .setNegativeButton(R.string.common_cancel, (dialog, which) -> rejectProposal(action))
                .setNeutralButton(R.string.ask_action_adjust, (dialog, which) -> prepareAdjustment(action))
                .setPositiveButton(R.string.ask_create_task_confirmation_execute, (dialog, which) ->
                        viewModel.executeTaskAction(action)
                )
                .show();
    }

    private void showFocusSessionConfirmation(TaskAction action) {
        String message = getString(
                R.string.ask_focus_confirmation_format,
                action.getTargetTask(),
                action.getFocusMinutes()
        );
        message = appendMatchEvidence(message, action);
        new AlertDialog.Builder(getActivity())
                .setTitle(R.string.ask_focus_confirmation_title)
                .setMessage(message)
                .setNegativeButton(R.string.common_cancel, (dialog, which) -> rejectProposal(action))
                .setNeutralButton(R.string.ask_action_adjust, (dialog, which) -> prepareAdjustment(action))
                .setPositiveButton(R.string.ask_focus_confirmation_execute, (dialog, which) ->
                        viewModel.executeTaskAction(action)
                )
                .show();
    }

    private void showPlanExecutionConfirmation(TaskAction action) {
        String plannedStart = DateFormat.format(
                getString(R.string.ask_plan_time_pattern),
                action.getPlannedStart()
        ).toString();
        String message = getString(
                R.string.ask_plan_confirmation_format,
                action.getTargetTask(),
                plannedStart,
                action.getFocusMinutes(),
                action.getReminderBeforeMinutes(),
                formatPlanSubtasks(action.getSubtasks()),
                action.getReply()
        );
        message = appendMatchEvidence(message, action);
        new AlertDialog.Builder(getActivity())
                .setTitle(R.string.ask_plan_confirmation_title)
                .setMessage(message)
                .setNegativeButton(R.string.common_cancel, (dialog, which) -> rejectProposal(action))
                .setNeutralButton(R.string.ask_action_adjust, (dialog, which) -> prepareAdjustment(action))
                .setPositiveButton(R.string.ask_plan_confirmation_execute, (dialog, which) ->
                        viewModel.executeTaskAction(action)
                )
                .show();
    }

    private String formatPlanSubtasks(List<String> subtasks) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < subtasks.size(); i++) {
            if (builder.length() > 0) {
                builder.append('\n');
            }
            builder.append(i + 1).append(". ").append(subtasks.get(i));
        }
        return builder.toString();
    }

    private String appendMatchEvidence(String message, TaskAction action) {
        int labelRes;
        if (TaskMatchType.STABLE_ID.equals(action.getMatchType())) {
            labelRes = R.string.ask_match_stable_id;
        } else if (TaskMatchType.UNIQUE_TITLE.equals(action.getMatchType())) {
            labelRes = R.string.ask_match_unique_title;
        } else if (TaskMatchType.MULTIPLE_CANDIDATES.equals(action.getMatchType())) {
            labelRes = R.string.ask_match_multiple;
        } else {
            return message;
        }
        return message + "\n\n" + getString(labelRes);
    }

    private String formatCoverage(TaskAction action) {
        if ("full".equals(action.getCoverageStatus())) {
            return getString(R.string.ask_study_plan_coverage_full);
        }
        if ("unknown".equals(action.getCoverageStatus())) {
            return getString(R.string.ask_study_plan_coverage_unknown);
        }
        if (action.getUnplannedTaskIds().isEmpty()) {
            return getString(R.string.ask_study_plan_coverage_remaining);
        }
        return getString(
                R.string.ask_study_plan_coverage_partial,
                action.getUnplannedTaskIds().size()
        );
    }

    private String formatPlanReasons(List<String> reasonCodes) {
        StringBuilder result = new StringBuilder();
        for (String code : reasonCodes) {
            int labelRes;
            if ("continue_progress".equals(code)) {
                labelRes = R.string.ask_plan_reason_continue;
            } else if ("large_workload".equals(code)) {
                labelRes = R.string.ask_plan_reason_large;
            } else if ("unfinished_work".equals(code)) {
                labelRes = R.string.ask_plan_reason_unfinished;
            } else {
                continue;
            }
            if (result.length() > 0) {
                result.append("、");
            }
            result.append(getString(labelRes));
        }
        return result.toString();
    }

    private void prepareAdjustment(TaskAction action) {
        String prompt = getString(
                R.string.ask_action_adjust_prompt,
                action.getTargetTask() == null ? "" : action.getTargetTask()
        );
        questionEditText.setText(prompt);
        questionEditText.setSelection(questionEditText.length());
        questionEditText.requestFocus();
    }

    private void rejectProposal(TaskAction action) {
        viewModel.rejectTaskAction(action, getString(R.string.ask_action_rejected_message));
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupHoldToTalk() {
        float cancelDistance = getResources().getDimension(R.dimen.hold_to_talk_cancel_distance);
        holdToTalkController = new HoldToTalkTouchController(
                cancelDistance,
                new HoldToTalkTouchController.Listener() {
                    @Override
                    public boolean onHoldStartRequested() {
                        return beginVoiceHold();
                    }

                    @Override
                    public void onCancelStateChanged(boolean cancelPending) {
                        voiceCancelPending = cancelPending;
                    }

                    @Override
                    public void onDurationChanged(int elapsedSeconds) {
                        renderVoiceGesture(elapsedSeconds);
                    }

                    @Override
                    public void onHoldReleased(boolean cancelled) {
                        finishVoiceHold(cancelled);
                    }
                }
        );
        voiceInputButton.setOnTouchListener(holdToTalkController);
    }

    private boolean beginVoiceHold() {
        if (chatBusy) {
            return false;
        }
        if (!(getActivity() instanceof MainActivity)) {
            showToast(getString(R.string.voice_record_unavailable));
            return false;
        }
        if (ContextCompat.checkSelfPermission(getActivity(), Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            voiceHoldActive = true;
            voiceCancelPending = false;
            voiceBusy = true;
            updateComposerControls();
            viewModel.startVoiceRecording();
            return true;
        }
        ((MainActivity) getActivity()).requestMicrophonePermission(granted -> {
            if (!isAdded()) {
                return;
            }
            if (granted) {
                showToast(getString(R.string.voice_hold_permission_ready));
            } else {
                showToast(getString(R.string.voice_record_permission_denied));
            }
        });
        return false;
    }

    private void renderVoiceGesture(int elapsedSeconds) {
        int backgroundColor = voiceCancelPending ? R.color.color_danger : R.color.color_primary;
        int textRes = voiceCancelPending
                ? R.string.voice_hold_cancel_format
                : R.string.voice_hold_recording_format;
        String status = getString(textRes, DateUtils.formatElapsedTime(elapsedSeconds));
        voiceInputButton.setText(voiceCancelPending
                ? R.string.voice_hold_release_cancel
                : R.string.voice_hold_release);
        voiceInputButton.setTextColor(ContextCompat.getColor(voiceInputButton.getContext(), R.color.color_on_primary));
        voiceInputButton.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(voiceInputButton.getContext(), backgroundColor)
        ));
        voiceStatusText.setText(status);
        voiceStatusText.setTextColor(ContextCompat.getColor(voiceStatusText.getContext(), backgroundColor));
        voiceStatusText.setVisibility(View.VISIBLE);
    }

    private void finishVoiceHold(boolean cancelled) {
        voiceHoldActive = false;
        voiceCancelPending = false;
        if (cancelled) {
            viewModel.cancelVoiceRecording();
            voiceBusy = false;
            updateComposerControls();
            showToast(getString(R.string.voice_record_cancelled));
            return;
        }
        voiceBusy = true;
        renderVoiceProcessingState();
        updateComposerControls();
        viewModel.stopVoiceRecording();
    }

    private void renderVoiceRecordingResult(AppResult<Uri> result) {
        if (result.getStatus() == AppResult.Status.LOADING) {
            voiceBusy = true;
            updateComposerControls();
            return;
        }
        if (result.getStatus() == AppResult.Status.STREAMING) {
            voiceBusy = true;
            updateComposerControls();
            return;
        }
        if (holdToTalkController != null) {
            holdToTalkController.reset();
        }
        voiceHoldActive = false;
        voiceBusy = result.getStatus() == AppResult.Status.SUCCESS;
        if (voiceBusy) {
            renderVoiceProcessingState();
        }
        updateComposerControls();
        if (result.getStatus() == AppResult.Status.ERROR || result.getStatus() == AppResult.Status.EMPTY) {
            showToast(result.getMessage() == null
                    ? getString(R.string.voice_record_failed)
                    : result.getMessage());
        }
    }

    private void renderVoiceTranscriptionResult(AppResult<String> result) {
        if (result.getStatus() == AppResult.Status.LOADING) {
            voiceBusy = true;
            renderVoiceProcessingState();
            updateComposerControls();
            return;
        }
        voiceBusy = false;
        updateComposerControls();
        if (result.getStatus() == AppResult.Status.SUCCESS && result.getData() != null) {
            questionEditText.setText(result.getData());
            questionEditText.setSelection(result.getData().length());
            showToast(getString(R.string.ask_voice_transcription_ready));
            return;
        }
        showToast(result.getMessage() == null
                ? getString(R.string.ask_voice_transcription_failed)
                : result.getMessage());
    }

    private void updateComposerControls() {
        boolean inputEnabled = !chatBusy && !voiceBusy;
        questionEditText.setEnabled(inputEnabled);
        sendButton.setEnabled(inputEnabled);
        clearButton.setEnabled(inputEnabled && hasMessages);
        voiceInputButton.setEnabled(!chatBusy && (!voiceBusy || voiceHoldActive));
        if (!voiceHoldActive) {
            if (voiceBusy) {
                renderVoiceProcessingState();
            } else {
                resetVoiceUi();
            }
        }
        progressBar.setVisibility(chatBusy || (voiceBusy && !voiceHoldActive)
                ? View.VISIBLE
                : View.GONE);
    }

    private void renderVoiceProcessingState() {
        voiceInputButton.setText(R.string.voice_hold_processing);
        voiceInputButton.setTextColor(ContextCompat.getColor(
                voiceInputButton.getContext(), R.color.color_primary
        ));
        voiceInputButton.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(voiceInputButton.getContext(), R.color.color_primary_soft)
        ));
        voiceStatusText.setText(R.string.voice_hold_processing);
        voiceStatusText.setTextColor(ContextCompat.getColor(
                voiceStatusText.getContext(), R.color.color_text_secondary
        ));
        voiceStatusText.setVisibility(View.VISIBLE);
    }

    private void resetVoiceUi() {
        voiceInputButton.setText(R.string.voice_hold_idle);
        voiceInputButton.setTextColor(ContextCompat.getColor(
                voiceInputButton.getContext(), R.color.color_primary
        ));
        voiceInputButton.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(voiceInputButton.getContext(), R.color.color_primary_soft)
        ));
        voiceStatusText.setVisibility(View.GONE);
    }

    private void showToast(String message) {
        if (getActivity() != null) {
            Toast.makeText(getActivity(), message, Toast.LENGTH_SHORT).show();
        }
    }

    private void showTaskOperationResult(String message) {
        if (message != null && !message.isEmpty()) {
            if ("TASK_COMPLETE_FAILED".equals(message)) {
                message = getString(R.string.ask_task_complete_error);
            } else if ("TASK_STATE_CHANGED".equals(message)
                    || PlanTaskResult.ERROR_STATE_CHANGED.equals(message)
                    || StudyPlanApplyResult.ERROR_STATE_CHANGED.equals(message)) {
                message = getString(R.string.ask_task_state_changed);
            } else if ("TASK_STATE_INVALID".equals(message)) {
                message = getString(R.string.ask_task_state_invalid);
            } else if (PlanTaskResult.ERROR_TASK_NOT_FOUND.equals(message)) {
                message = getString(R.string.ask_plan_task_not_found);
            } else if (PlanTaskResult.ERROR_TASK_INACTIVE.equals(message)) {
                message = getString(R.string.ask_plan_task_inactive);
            } else if (PlanTaskResult.ERROR_TIME_INVALID.equals(message)) {
                message = getString(R.string.ask_plan_time_invalid);
            } else if (message.startsWith(PlanTaskResult.ERROR_TIME_CONFLICT + ":")) {
                message = getString(
                        R.string.ask_plan_time_conflict,
                        message.substring(message.indexOf(':') + 1)
                );
            } else if (PlanTaskResult.ERROR_APPLY_FAILED.equals(message)) {
                message = getString(R.string.ask_plan_apply_failed);
            } else if (AppConstants.ERROR_CHAT_CREATE_INVALID.equals(message)) {
                message = getString(R.string.ask_create_task_invalid);
            } else if (AppConstants.ERROR_CHAT_CREATE_FAILED.equals(message)) {
                message = getString(R.string.ask_create_task_failed);
            } else if ("FOCUS_ALREADY_ACTIVE".equals(message)) {
                message = getString(R.string.focus_already_active);
            } else if ("FOCUS_TASK_UNAVAILABLE".equals(message)) {
                message = getString(R.string.focus_task_unavailable);
            } else if (AppConstants.ERROR_FOCUS_START_FAILED.equals(message)) {
                message = getString(R.string.focus_error);
            } else if (AppConstants.ERROR_FOCUS_INVALID_DURATION.equals(message)) {
                message = getString(R.string.ask_focus_invalid_duration);
            } else if (StudyPlanApplyResult.ERROR_INVALID.equals(message)) {
                message = getString(R.string.ask_study_plan_invalid);
            } else if (StudyPlanApplyResult.ERROR_CONFLICT.equals(message)) {
                message = getString(R.string.ask_study_plan_conflict);
            } else if (StudyPlanApplyResult.ERROR_TASK_UNAVAILABLE.equals(message)) {
                message = getString(R.string.ask_study_plan_task_unavailable);
            } else if (StudyPlanApplyResult.ERROR_APPLY_FAILED.equals(message)) {
                message = getString(R.string.ask_study_plan_apply_failed);
            } else if (UpdateTaskResult.ERROR_INVALID.equals(message)) {
                message = getString(R.string.ask_update_task_invalid);
            } else if (UpdateTaskResult.ERROR_TASK_NOT_FOUND.equals(message)) {
                message = getString(R.string.ask_update_task_not_found);
            } else if (UpdateTaskResult.ERROR_FAILED.equals(message)) {
                message = getString(R.string.ask_update_task_failed);
            }
            Toast.makeText(getActivity(), message, Toast.LENGTH_SHORT).show();
        }
    }

    private void renderPlanExecutionResult(PlanTaskResult result) {
        if (result == null || getActivity() == null) {
            return;
        }
        if (result.isNeedPermission() && getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).requestReminderPermission(
                    result.getPermissionToRequest()
            );
        }
        int messageRes = getPlanResultMessage(result.getMessage());
        Toast.makeText(getActivity(), messageRes, Toast.LENGTH_SHORT).show();
    }

    private int getPlanResultMessage(String message) {
        if (PlanTaskResult.MESSAGE_REMINDER_UNAVAILABLE.equals(message)) {
            return R.string.ask_plan_saved_reminder_unavailable;
        }
        if (PlanTaskResult.MESSAGE_REMINDER_FAILED.equals(message)) {
            return R.string.ask_plan_saved_reminder_failed;
        }
        if (PlanTaskResult.MESSAGE_OLD_REMINDER_CANCEL_FAILED.equals(message)) {
            return R.string.ask_plan_saved_old_reminder_warning;
        }
        return R.string.ask_plan_saved;
    }

    private void renderCreateTaskResult(SaveCardResult result) {
        if (result == null || getActivity() == null) {
            return;
        }
        if (result.isNeedPermission() && getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).requestReminderPermission(
                    result.getPermissionToRequest()
            );
        }
        int messageRes = result.isReminderScheduled()
                ? R.string.ask_create_task_saved
                : R.string.ask_create_task_saved_reminder_warning;
        Toast.makeText(getActivity(), messageRes, Toast.LENGTH_SHORT).show();
        if (!result.isNeedPermission() && getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openTaskPage();
        }
    }

    private void renderFocusSessionResult(FocusSession session) {
        if (session == null || getActivity() == null) {
            return;
        }
        Toast.makeText(
                getActivity(),
                getString(R.string.ask_focus_started, session.getPlannedMinutes()),
                Toast.LENGTH_SHORT
        ).show();
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openTaskPage();
        }
    }

    private void renderStudyPlanResult(StudyPlanApplyResult result) {
        if (result == null || getActivity() == null) {
            return;
        }
        if (result.isNeedPermission() && getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).requestReminderPermission(result.getPermissionToRequest());
        }
        int messageRes = R.string.ask_study_plan_saved;
        if (StudyPlanApplyResult.MESSAGE_REMINDER_UNAVAILABLE.equals(result.getMessage())) {
            messageRes = R.string.ask_study_plan_reminder_unavailable;
        } else if (StudyPlanApplyResult.MESSAGE_REMINDER_PARTIAL.equals(result.getMessage())) {
            messageRes = R.string.ask_study_plan_reminder_partial;
        } else if (StudyPlanApplyResult.MESSAGE_CANCEL_WARNING.equals(result.getMessage())) {
            messageRes = R.string.ask_study_plan_cancel_warning;
        }
        Toast.makeText(getActivity(), messageRes, Toast.LENGTH_SHORT).show();
    }

    private void renderUpdateTaskResult(UpdateTaskResult result) {
        if (result == null || getActivity() == null) {
            return;
        }
        if (result.isNeedPermission() && getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).requestReminderPermission(
                    result.getPermissionToRequest()
            );
        }
        int messageRes = R.string.ask_update_task_success;
        if (UpdateTaskResult.MESSAGE_REMINDER_UNAVAILABLE.equals(result.getMessage())) {
            messageRes = R.string.ask_update_task_reminder_unavailable;
        } else if (UpdateTaskResult.MESSAGE_REMINDER_PARTIAL.equals(result.getMessage())) {
            messageRes = R.string.ask_update_task_reminder_partial;
        } else if (UpdateTaskResult.MESSAGE_CANCEL_WARNING.equals(result.getMessage())) {
            messageRes = R.string.ask_update_task_cancel_warning;
        }
        Toast.makeText(getActivity(), messageRes, Toast.LENGTH_SHORT).show();
    }

    private void renderProactivePrompt(AppResult<ProactivePrompt> result) {
        if (result.getStatus() == AppResult.Status.LOADING) {
            return;
        }
        if (result.getStatus() == AppResult.Status.SUCCESS && result.getData() != null) {
            proactivePromptBlock.setVisibility(View.VISIBLE);
            proactivePromptText.setText(ProactivePromptTextFormatter.format(getActivity(), result.getData()));
            return;
        }
        proactivePromptBlock.setVisibility(View.GONE);
        if (result.getStatus() == AppResult.Status.ERROR && getActivity() != null) {
            Toast.makeText(getActivity(), R.string.ask_proactive_load_error, Toast.LENGTH_SHORT).show();
        }
    }

    private String getActionLabel(String action) {
        switch (action) {
            case "complete": return "完成";
            case "start": return "开始";
            case "cancel": return "取消";
            case "delete": return "删除";
            case "update_task": return "修改";
            case "query": return "查询";
            case "modify": return "修改";
            case "remind": return "设置提醒";
            case "plan_execution": return "制定执行计划";
            case "create_task": return "新建任务";
            case "start_focus": return "开始专注";
            case "plan_study_day": return "安排整日学习";
            case "replan_study_day": return "重排剩余学习";
            default: return "操作";
        }
    }
}
