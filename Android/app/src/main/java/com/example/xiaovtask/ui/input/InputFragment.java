package com.example.xiaovtask.ui.input;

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
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.ui.main.MainActivity;

@SuppressWarnings("deprecation")
public class InputFragment extends Fragment {
    private EditText noticeEditText;
    private TextView messageText;
    private ProgressBar progressBar;
    private Button analyzeButton;
    private InputViewModel viewModel;
    private Observer<AppResult<RecognitionResult>> recognitionObserver;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_input, container, false);
        bindViews(view);
        setupViewModel();
        noticeEditText.setText(R.string.input_sample_notice);
        analyzeButton.setOnClickListener(button -> analyzeNotice());
        return view;
    }

    @Override
    public void onDestroyView() {
        if (viewModel != null && recognitionObserver != null) {
            viewModel.getRecognitionResult().removeObserver(recognitionObserver);
        }
        super.onDestroyView();
    }

    private void bindViews(View view) {
        noticeEditText = view.findViewById(R.id.noticeEditText);
        messageText = view.findViewById(R.id.inputMessageText);
        progressBar = view.findViewById(R.id.inputProgressBar);
        analyzeButton = view.findViewById(R.id.analyzeNoticeButton);
    }

    private void setupViewModel() {
        viewModel = new InputViewModel(ServiceLocator.provideNoticeRepository());
        recognitionObserver = this::renderRecognitionResult;
        viewModel.getRecognitionResult().observeForever(recognitionObserver);
    }

    private void analyzeNotice() {
        viewModel.analyzeNotice(noticeEditText.getText().toString());
    }

    private void renderRecognitionResult(AppResult<RecognitionResult> result) {
        if (result.getStatus() == AppResult.Status.LOADING) {
            progressBar.setVisibility(View.VISIBLE);
            analyzeButton.setEnabled(false);
            messageText.setVisibility(View.GONE);
            return;
        }
        progressBar.setVisibility(View.GONE);
        analyzeButton.setEnabled(true);
        if (result.getStatus() == AppResult.Status.SUCCESS) {
            ((MainActivity) getActivity()).openConfirmPage(result.getData());
            return;
        }
        messageText.setText(result.getMessage() == null ? getString(R.string.input_analyze_error) : result.getMessage());
        messageText.setVisibility(View.VISIBLE);
    }
}
