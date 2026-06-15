package com.example.xiaovtask.ui.confirm;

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

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.model.SaveCardResult;
import com.example.xiaovtask.ui.main.MainActivity;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

@SuppressWarnings("deprecation")
public class ConfirmFragment extends Fragment {
    private static final String ARG_RAW_TEXT = "raw_text";
    private static final String ARG_TITLE = "title";
    private static final String ARG_SUBJECT = "subject";
    private static final String ARG_DEADLINE = "deadline";
    private static final String ARG_REMINDER_MINUTES = "reminder_minutes";
    private static final String ARG_SUBTASKS = "subtasks";

    private EditText titleEditText;
    private EditText subjectEditText;
    private EditText deadlineEditText;
    private EditText reminderEditText;
    private TextView sourceText;
    private TextView messageText;
    private ProgressBar progressBar;
    private Button saveButton;
    private ConfirmViewModel viewModel;
    private Observer<AppResult<SaveCardResult>> saveObserver;
    private ArrayList<String> suggestedSubtasks;

    public static ConfirmFragment newInstance(RecognitionResult result) {
        ConfirmFragment fragment = new ConfirmFragment();
        Bundle args = new Bundle();
        args.putString(ARG_RAW_TEXT, result.getRawText());
        args.putString(ARG_TITLE, result.getTitle());
        args.putString(ARG_SUBJECT, result.getSubject());
        args.putLong(ARG_DEADLINE, result.getDeadline());
        args.putInt(ARG_REMINDER_MINUTES, result.getReminderBeforeMinutes());
        args.putStringArrayList(ARG_SUBTASKS, new ArrayList<>(result.getSuggestedSubtasks()));
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_confirm, container, false);
        bindViews(view);
        setupInitialValues();
        setupViewModel();
        saveButton.setOnClickListener(button -> saveEditedResult());
        return view;
    }

    @Override
    public void onDestroyView() {
        if (viewModel != null && saveObserver != null) {
            viewModel.getSaveResult().removeObserver(saveObserver);
        }
        super.onDestroyView();
    }

    private void bindViews(View view) {
        titleEditText = view.findViewById(R.id.confirmTitleEditText);
        subjectEditText = view.findViewById(R.id.confirmSubjectEditText);
        deadlineEditText = view.findViewById(R.id.confirmDeadlineEditText);
        reminderEditText = view.findViewById(R.id.confirmReminderEditText);
        sourceText = view.findViewById(R.id.confirmSourceText);
        messageText = view.findViewById(R.id.confirmMessageText);
        progressBar = view.findViewById(R.id.confirmProgressBar);
        saveButton = view.findViewById(R.id.confirmSaveButton);
    }

    private void setupInitialValues() {
        Bundle args = getArguments();
        if (args == null) {
            return;
        }
        titleEditText.setText(args.getString(ARG_TITLE));
        subjectEditText.setText(args.getString(ARG_SUBJECT));
        deadlineEditText.setText(formatDeadline(args.getLong(ARG_DEADLINE)));
        reminderEditText.setText(String.valueOf(args.getInt(ARG_REMINDER_MINUTES)));
        sourceText.setText(args.getString(ARG_RAW_TEXT));
        suggestedSubtasks = args.getStringArrayList(ARG_SUBTASKS);
        if (suggestedSubtasks == null) {
            suggestedSubtasks = new ArrayList<>();
        }
    }

    private void setupViewModel() {
        viewModel = new ConfirmViewModel(ServiceLocator.provideTaskRepository());
        saveObserver = this::renderSaveResult;
        viewModel.getSaveResult().observeForever(saveObserver);
    }

    private void saveEditedResult() {
        Long deadline = parseDeadline(deadlineEditText.getText().toString());
        if (deadline == null) {
            messageText.setText(R.string.confirm_deadline_error);
            messageText.setVisibility(View.VISIBLE);
            return;
        }
        RecognitionResult result = new RecognitionResult();
        result.setRawText(sourceText.getText().toString());
        result.setTitle(titleEditText.getText().toString());
        result.setSubject(subjectEditText.getText().toString());
        result.setDeadline(deadline);
        result.setReminderBeforeMinutes(parseReminderMinutes());
        result.setSuggestedSubtasks(suggestedSubtasks);
        viewModel.saveRecognitionResult(result);
    }

    private void renderSaveResult(AppResult<SaveCardResult> result) {
        if (result.getStatus() == AppResult.Status.LOADING) {
            progressBar.setVisibility(View.VISIBLE);
            saveButton.setEnabled(false);
            messageText.setVisibility(View.GONE);
            return;
        }
        progressBar.setVisibility(View.GONE);
        saveButton.setEnabled(true);
        if (result.getStatus() == AppResult.Status.SUCCESS) {
            Toast.makeText(getActivity(), result.getData().getMessage(), Toast.LENGTH_SHORT).show();
            ((MainActivity) getActivity()).openTaskPage();
            return;
        }
        messageText.setText(result.getMessage() == null ? getString(R.string.confirm_save_error) : result.getMessage());
        messageText.setVisibility(View.VISIBLE);
    }

    private String formatDeadline(long deadline) {
        SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        formatter.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        return formatter.format(new Date(deadline));
    }

    private Long parseDeadline(String value) {
        try {
            SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
            formatter.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
            formatter.setLenient(false);
            Date date = formatter.parse(value);
            return date == null ? null : date.getTime();
        } catch (Exception exception) {
            return null;
        }
    }

    private int parseReminderMinutes() {
        try {
            return Integer.parseInt(reminderEditText.getText().toString());
        } catch (Exception exception) {
            return 60;
        }
    }
}
