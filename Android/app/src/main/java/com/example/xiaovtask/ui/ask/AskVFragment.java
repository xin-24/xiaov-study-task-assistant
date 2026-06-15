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

import androidx.lifecycle.Observer;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.di.ServiceLocator;

@SuppressWarnings("deprecation")
public class AskVFragment extends Fragment {
    private EditText questionEditText;
    private TextView currentQuestionText;
    private TextView answerText;
    private ProgressBar progressBar;
    private Button sendButton;
    private AskVViewModel viewModel;
    private Observer<AppResult<String>> answerObserver;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_ask_v, container, false);
        bindViews(view);
        setupViewModel();
        questionEditText.setText(R.string.ask_sample_question);
        sendButton.setOnClickListener(button -> sendQuestion());
        return view;
    }

    @Override
    public void onDestroyView() {
        if (viewModel != null && answerObserver != null) {
            viewModel.getAnswerResult().removeObserver(answerObserver);
        }
        super.onDestroyView();
    }

    private void bindViews(View view) {
        questionEditText = view.findViewById(R.id.askQuestionEditText);
        currentQuestionText = view.findViewById(R.id.askCurrentQuestionText);
        answerText = view.findViewById(R.id.askAnswerText);
        progressBar = view.findViewById(R.id.askProgressBar);
        sendButton = view.findViewById(R.id.askSendButton);
    }

    private void setupViewModel() {
        viewModel = new AskVViewModel(ServiceLocator.provideAskVService());
        answerObserver = this::renderAnswer;
        viewModel.getAnswerResult().observeForever(answerObserver);
    }

    private void sendQuestion() {
        String question = questionEditText.getText().toString().trim();
        if (question.isEmpty()) {
            viewModel.ask(question);
            return;
        }
        currentQuestionText.setText(question);
        questionEditText.setText("");
        viewModel.ask(question);
    }

    private void renderAnswer(AppResult<String> result) {
        if (result.getStatus() == AppResult.Status.LOADING) {
            progressBar.setVisibility(View.VISIBLE);
            answerText.setVisibility(View.VISIBLE);
            answerText.setText("");
            sendButton.setEnabled(false);
            return;
        }
        if (result.getStatus() == AppResult.Status.STREAMING) {
            progressBar.setVisibility(View.VISIBLE);
            answerText.setVisibility(View.VISIBLE);
            answerText.setText(result.getData());
            sendButton.setEnabled(false);
            return;
        }
        progressBar.setVisibility(View.GONE);
        sendButton.setEnabled(true);
        answerText.setVisibility(View.VISIBLE);
        if (result.getStatus() == AppResult.Status.SUCCESS) {
            answerText.setText(result.getData());
        } else if (result.getStatus() == AppResult.Status.EMPTY) {
            answerText.setText(result.getMessage());
        } else {
            answerText.setText(result.getMessage() == null
                    ? getString(R.string.ask_error)
                    : result.getMessage());
        }
    }
}
