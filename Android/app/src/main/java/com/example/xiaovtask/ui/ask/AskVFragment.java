package com.example.xiaovtask.ui.ask;

import android.app.AlertDialog;
import android.app.Fragment;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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
import com.example.xiaovtask.util.ProactivePromptTextFormatter;

import java.util.List;

@SuppressWarnings("deprecation")
public class AskVFragment extends Fragment {
    private RecyclerView messageRecyclerView;
    private TextView emptyText;
    private EditText questionEditText;
    private ProgressBar progressBar;
    private Button sendButton;
    private Button clearButton;
    private LinearLayout proactivePromptBlock;
    private TextView proactivePromptText;
    private ChatMessageAdapter messageAdapter;
    private AskVViewModel viewModel;
    private Observer<AppResult<List<ChatMessage>>> messageObserver;
    private Observer<TaskAction> actionObserver;
    private Observer<String> taskOperationObserver;
    private Observer<AppResult<ProactivePrompt>> proactivePromptObserver;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_ask_v, container, false);
        bindViews(view);
        setupMessages();
        setupViewModel();
        sendButton.setOnClickListener(button -> sendQuestion());
        clearButton.setOnClickListener(button -> showClearDialog());
        viewModel.loadMessages();
        viewModel.loadProactivePrompt();
        return view;
    }

    @Override
    public void onDestroyView() {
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
        if (messageAdapter != null) {
            messageAdapter.release();
        }
        super.onDestroyView();
    }

    private void bindViews(View view) {
        messageRecyclerView = view.findViewById(R.id.askMessageRecyclerView);
        emptyText = view.findViewById(R.id.askEmptyText);
        questionEditText = view.findViewById(R.id.askQuestionEditText);
        progressBar = view.findViewById(R.id.askProgressBar);
        sendButton = view.findViewById(R.id.askSendButton);
        clearButton = view.findViewById(R.id.askClearButton);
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
                ServiceLocator.provideProactivePromptRepository()
        );
        messageObserver = this::renderMessages;
        viewModel.getMessageResult().observeForever(messageObserver);
        actionObserver = this::showActionConfirmation;
        viewModel.getActionResult().observeForever(actionObserver);
        taskOperationObserver = this::showTaskOperationResult;
        viewModel.getTaskOperationResult().observeForever(taskOperationObserver);
        proactivePromptObserver = this::renderProactivePrompt;
        viewModel.getProactivePromptResult().observeForever(proactivePromptObserver);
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
        progressBar.setVisibility(View.VISIBLE);
        sendButton.setEnabled(false);
        clearButton.setEnabled(false);
    }

    private void showMessages(List<ChatMessage> messages, boolean streaming) {
        progressBar.setVisibility(streaming ? View.VISIBLE : View.GONE);
        sendButton.setEnabled(!streaming);
        clearButton.setEnabled(!streaming && messages != null && !messages.isEmpty());
        emptyText.setVisibility(View.GONE);
        messageRecyclerView.setVisibility(View.VISIBLE);
        if (streaming) {
            messageAdapter.submitStreamingMessages(messages);
        } else {
            messageAdapter.submitCompletedMessages(messages);
        }
        scrollToLatestMessage();
    }

    private void showEmpty(String message) {
        progressBar.setVisibility(View.GONE);
        sendButton.setEnabled(true);
        clearButton.setEnabled(false);
        messageRecyclerView.setVisibility(View.GONE);
        emptyText.setVisibility(View.VISIBLE);
        messageAdapter.submitMessages(null);
        emptyText.setText(message == null ? getString(R.string.ask_empty_message) : message);
    }

    private void showError(String message) {
        progressBar.setVisibility(View.GONE);
        sendButton.setEnabled(true);
        clearButton.setEnabled(true);
        Toast.makeText(
                getActivity(),
                message == null ? getString(R.string.ask_error) : message,
                Toast.LENGTH_SHORT
        ).show();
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
