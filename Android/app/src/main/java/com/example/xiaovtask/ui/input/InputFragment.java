package com.example.xiaovtask.ui.input;

import android.app.Activity;
import android.app.Fragment;
import android.content.Intent;
import android.net.Uri;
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
    private static final int REQUEST_PICK_NOTICE_IMAGE = 1001;
    private static final int REQUEST_PICK_AUDIO = 1002;

    private EditText noticeEditText;
    private TextView messageText;
    private ProgressBar progressBar;
    private Button analyzeButton;
    private Button uploadImageButton;
    private Button voiceInputButton;
    private InputViewModel viewModel;
    private Observer<AppResult<RecognitionResult>> recognitionObserver;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_input, container, false);
        bindViews(view);
        setupViewModel();
        noticeEditText.setText(R.string.input_sample_notice);
        analyzeButton.setOnClickListener(button -> analyzeNotice());
        uploadImageButton.setOnClickListener(button -> openImagePicker());
        voiceInputButton.setOnClickListener(button -> openAudioPicker());
        return view;
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK || data == null) {
            return;
        }
        Uri uri = data.getData();
        if (uri == null) {
            return;
        }
        persistImageReadPermission(data, uri);
        if (requestCode == REQUEST_PICK_NOTICE_IMAGE) {
            viewModel.analyzeNoticeImage(uri);
        } else if (requestCode == REQUEST_PICK_AUDIO) {
            viewModel.analyzeNoticeAudio(uri);
        }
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
        uploadImageButton = view.findViewById(R.id.uploadNoticeImageButton);
        voiceInputButton = view.findViewById(R.id.voiceInputButton);
    }

    private void setupViewModel() {
        viewModel = new InputViewModel(ServiceLocator.provideNoticeRepository());
        recognitionObserver = this::renderRecognitionResult;
        viewModel.getRecognitionResult().observeForever(recognitionObserver);
    }

    private void analyzeNotice() {
        viewModel.analyzeNotice(noticeEditText.getText().toString());
    }

    private void openImagePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(Intent.createChooser(intent, getString(R.string.upload_notice_image)), REQUEST_PICK_NOTICE_IMAGE);
    }

    private void openAudioPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "audio/wav", "audio/x-wav", "audio/pcm", "audio/x-pcm", "audio/L16"
        });
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(
                Intent.createChooser(intent, getString(R.string.select_asr_audio)),
                REQUEST_PICK_AUDIO
        );
    }

    private void persistImageReadPermission(Intent data, Uri imageUri) {
        if (getActivity() == null) {
            return;
        }
        int flags = data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION;
        if (flags == 0) {
            return;
        }
        try {
            getActivity().getContentResolver().takePersistableUriPermission(
                    imageUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
            );
        } catch (SecurityException ignored) {
            // Temporary read permission is enough for the immediate upload.
        }
    }

    private void renderRecognitionResult(AppResult<RecognitionResult> result) {
        if (result.getStatus() == AppResult.Status.LOADING) {
            progressBar.setVisibility(View.VISIBLE);
            analyzeButton.setEnabled(false);
            uploadImageButton.setEnabled(false);
            voiceInputButton.setEnabled(false);
            messageText.setVisibility(View.GONE);
            return;
        }
        progressBar.setVisibility(View.GONE);
        analyzeButton.setEnabled(true);
        uploadImageButton.setEnabled(true);
        voiceInputButton.setEnabled(true);
        if (result.getStatus() == AppResult.Status.SUCCESS) {
            ((MainActivity) getActivity()).openConfirmPage(result.getData());
            return;
        }
        messageText.setText(result.getMessage() == null ? getString(R.string.input_analyze_error) : result.getMessage());
        messageText.setVisibility(View.VISIBLE);
    }
}
