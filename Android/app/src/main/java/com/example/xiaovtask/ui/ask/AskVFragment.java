package com.example.xiaovtask.ui.ask;

import android.app.Fragment;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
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

import java.util.List;

@SuppressWarnings("deprecation")
public class AskVFragment extends Fragment {
    private RecyclerView messageRecyclerView;
    private TextView emptyText;
    private EditText questionEditText;
    private ProgressBar progressBar;
    private Button sendButton;
    private ChatMessageAdapter messageAdapter;
    private AskVViewModel viewModel;
    private Observer<AppResult<List<ChatMessage>>> messageObserver;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_ask_v, container, false);
        bindViews(view);
        setupMessages();
        setupViewModel();
        sendButton.setOnClickListener(button -> sendQuestion());
        viewModel.loadMessages();
        return view;
    }

    @Override
    public void onDestroyView() {
        if (viewModel != null && messageObserver != null) {
            viewModel.getMessageResult().removeObserver(messageObserver);
        }
        super.onDestroyView();
    }

    private void bindViews(View view) {
        messageRecyclerView = view.findViewById(R.id.askMessageRecyclerView);
        emptyText = view.findViewById(R.id.askEmptyText);
        questionEditText = view.findViewById(R.id.askQuestionEditText);
        progressBar = view.findViewById(R.id.askProgressBar);
        sendButton = view.findViewById(R.id.askSendButton);
    }

    private void setupMessages() {
        messageAdapter = new ChatMessageAdapter();
        LinearLayoutManager layoutManager = new LinearLayoutManager(getActivity());
        layoutManager.setStackFromEnd(true);
        messageRecyclerView.setLayoutManager(layoutManager);
        messageRecyclerView.setAdapter(messageAdapter);
    }

    private void setupViewModel() {
        viewModel = new AskVViewModel(ServiceLocator.provideChatRepository());
        messageObserver = this::renderMessages;
        viewModel.getMessageResult().observeForever(messageObserver);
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
    }

    private void showMessages(List<ChatMessage> messages, boolean streaming) {
        progressBar.setVisibility(streaming ? View.VISIBLE : View.GONE);
        sendButton.setEnabled(!streaming);
        emptyText.setVisibility(View.GONE);
        messageRecyclerView.setVisibility(View.VISIBLE);
        messageAdapter.submitMessages(messages);
        scrollToLatestMessage();
    }

    private void showEmpty(String message) {
        progressBar.setVisibility(View.GONE);
        sendButton.setEnabled(true);
        messageRecyclerView.setVisibility(View.GONE);
        emptyText.setVisibility(View.VISIBLE);
        emptyText.setText(message == null ? getString(R.string.ask_empty_message) : message);
    }

    private void showError(String message) {
        progressBar.setVisibility(View.GONE);
        sendButton.setEnabled(true);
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
}
