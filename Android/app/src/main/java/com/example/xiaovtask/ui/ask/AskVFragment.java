package com.example.xiaovtask.ui.ask;

import android.animation.Animator;
import android.app.AlertDialog;
import android.app.Fragment;
import android.net.Uri;
import android.os.Bundle;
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

import androidx.lifecycle.Observer;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.ChatMessage;
import com.example.xiaovtask.model.ProactivePrompt;
import com.example.xiaovtask.model.TaskAction;
import com.example.xiaovtask.ui.main.MainActivity;
import com.example.xiaovtask.util.LoadingAnimationUtil;
import com.example.xiaovtask.util.ProactivePromptTextFormatter;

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
    private Button voiceInputButton;
    private LinearLayout proactivePromptBlock;
    private TextView proactivePromptText;
    private ChatMessageAdapter messageAdapter;
    private AskVViewModel viewModel;
    private Observer<AppResult<List<ChatMessage>>> messageObserver;
    private Observer<TaskAction> actionObserver;
    private Observer<String> taskOperationObserver;
    private Observer<AppResult<ProactivePrompt>> proactivePromptObserver;
    private Observer<AppResult<Uri>> voiceRecordingObserver;
    private Observer<AppResult<String>> voiceTranscriptionObserver;
    private boolean chatBusy;
    private boolean hasMessages;
    private boolean voiceBusy;
    private boolean voiceCanStop;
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
        voiceInputButton.setOnClickListener(button -> toggleVoiceRecording());
        emptyActionButton.setOnClickListener(button -> applySuggestedQuestion());
        viewModel.loadMessages();
        viewModel.loadProactivePrompt();
        return view;
    }

    @Override
    public void onDestroyView() {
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
    }

    private void setupViewModel() {
        viewModel = new AskVViewModel(
                ServiceLocator.provideChatRepository(),
                ServiceLocator.provideTaskRepository(),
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
        questionEditText.setText("");
        viewModel.ask(question);
    }

    private void retryFailedMessage(long assistantMessageId) {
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
        int itemCount = messageAdapter.getItemCount();
        if (itemCount <= 0) {
            return;
        }
        messageRecyclerView.post(() -> messageRecyclerView.scrollToPosition(itemCount - 1));
    }

    private void showActionConfirmation(TaskAction action) {
        if (getActivity() == null) return;
        String actionLabel = getActionLabel(action.getAction());
        String target = action.getTargetTask();
        String message = target.isEmpty()
                ? action.getReply()
                : "检测到你要" + actionLabel + "「" + target + "」任务\n\n" + action.getReply();

        new AlertDialog.Builder(getActivity())
                .setTitle("小V任务操作")
                .setMessage(message)
                .setNegativeButton("取消", null)
                .setPositiveButton("确认执行", (dialog, which) -> {
                    viewModel.executeTaskAction(action);
                })
                .show();
    }

    private void toggleVoiceRecording() {
        if (viewModel.isRecording()) {
            viewModel.stopVoiceRecording();
            return;
        }
        if (!(getActivity() instanceof MainActivity)) {
            showToast(getString(R.string.voice_record_unavailable));
            return;
        }
        voiceInputButton.setEnabled(false);
        ((MainActivity) getActivity()).requestMicrophonePermission(granted -> {
            if (!isAdded()) {
                return;
            }
            voiceInputButton.setEnabled(true);
            if (granted) {
                viewModel.startVoiceRecording();
            } else {
                showToast(getString(R.string.voice_record_permission_denied));
            }
        });
    }

    private void renderVoiceRecordingResult(AppResult<Uri> result) {
        if (result.getStatus() == AppResult.Status.LOADING) {
            voiceBusy = true;
            voiceCanStop = false;
            updateComposerControls();
            return;
        }
        if (result.getStatus() == AppResult.Status.STREAMING) {
            voiceBusy = true;
            voiceCanStop = true;
            updateComposerControls();
            return;
        }
        voiceBusy = result.getStatus() == AppResult.Status.SUCCESS;
        voiceCanStop = false;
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
            voiceCanStop = false;
            updateComposerControls();
            return;
        }
        voiceBusy = false;
        voiceCanStop = false;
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
        voiceInputButton.setEnabled(!chatBusy && (!voiceBusy || voiceCanStop));
        voiceInputButton.setText(voiceCanStop
                ? R.string.ask_voice_stop
                : R.string.ask_voice_start);
        progressBar.setVisibility(chatBusy || (voiceBusy && !voiceCanStop)
                ? View.VISIBLE
                : View.GONE);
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
            }
            Toast.makeText(getActivity(), message, Toast.LENGTH_SHORT).show();
        }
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
            case "query": return "查询";
            case "modify": return "修改";
            case "remind": return "设置提醒";
            default: return "操作";
        }
    }
}
