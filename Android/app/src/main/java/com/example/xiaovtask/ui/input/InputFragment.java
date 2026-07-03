package com.example.xiaovtask.ui.input;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Fragment;
import android.content.res.ColorStateList;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.lifecycle.Observer;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.ui.HoldToTalkTouchController;
import com.example.xiaovtask.ui.main.MainActivity;
import com.google.android.material.button.MaterialButton;

@SuppressWarnings("deprecation")
public class InputFragment extends Fragment {
    private static final int REQUEST_PICK_NOTICE_IMAGE = 1001;
    private static final int REQUEST_PICK_AUDIO = 1002;

    private EditText noticeEditText;
    private TextView messageText;
    private ProgressBar progressBar;
    private Button analyzeButton;
    private Button uploadImageButton;
    private MaterialButton voiceInputButton;
    private Button audioFileButton;
    private InputViewModel viewModel;
    private Observer<AppResult<RecognitionResult>> recognitionObserver;
    private Observer<AppResult<Uri>> voiceRecordingObserver;
    private HoldToTalkTouchController holdToTalkController;
    private boolean voiceCancelPending;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_input, container, false);
        bindViews(view);
        setupViewModel();
        noticeEditText.setText(R.string.input_sample_notice);
        analyzeButton.setOnClickListener(button -> analyzeNotice());
        uploadImageButton.setOnClickListener(button -> openImagePicker());
        setupHoldToTalk();
        audioFileButton.setOnClickListener(button -> openAudioPicker());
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
        if (holdToTalkController != null) {
            holdToTalkController.reset();
        }
        if (viewModel != null) {
            viewModel.cancelVoiceRecording();
        }
        if (viewModel != null && recognitionObserver != null) {
            viewModel.getRecognitionResult().removeObserver(recognitionObserver);
        }
        if (viewModel != null && voiceRecordingObserver != null) {
            viewModel.getVoiceRecordingResult().removeObserver(voiceRecordingObserver);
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
        audioFileButton = view.findViewById(R.id.audioFileInputButton);
    }

    private void setupViewModel() {
        viewModel = new InputViewModel(
                ServiceLocator.provideNoticeRepository(),
                ServiceLocator.provideVoiceRecorder()
        );
        recognitionObserver = this::renderRecognitionResult;
        viewModel.getRecognitionResult().observeForever(recognitionObserver);
        voiceRecordingObserver = this::renderVoiceRecordingResult;
        viewModel.getVoiceRecordingResult().observeForever(voiceRecordingObserver);
    }

    private void analyzeNotice() {
        viewModel.analyzeNotice(noticeEditText.getText().toString());
    }

    private void openImagePicker() {
        Intent intent;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+ uses the privacy-friendly system photo picker directly.
            intent = new Intent(MediaStore.ACTION_PICK_IMAGES);
        } else {
            // Older supported versions open the device gallery instead of Documents/Downloads.
            intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        }
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_PICK_NOTICE_IMAGE);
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
        if (!(getActivity() instanceof MainActivity)) {
            showInputMessage(getString(R.string.voice_record_unavailable));
            return false;
        }
        if (ContextCompat.checkSelfPermission(getActivity(), Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            setNonVoiceInputActionsEnabled(false);
            voiceInputButton.setEnabled(true);
            viewModel.startVoiceRecording();
            return true;
        }
        ((MainActivity) getActivity()).requestMicrophonePermission(granted -> {
            if (!isAdded()) {
                return;
            }
            if (granted) {
                showInputMessage(getString(R.string.voice_hold_permission_ready));
            } else {
                showInputMessage(getString(R.string.voice_record_permission_denied));
            }
        });
        return false;
    }

    private void renderVoiceGesture(int elapsedSeconds) {
        int backgroundColor = voiceCancelPending ? R.color.color_danger : R.color.color_primary;
        int textRes = voiceCancelPending
                ? R.string.voice_hold_cancel_format
                : R.string.voice_hold_recording_format;
        String duration = DateUtils.formatElapsedTime(elapsedSeconds);
        String status = getString(textRes, duration);
        voiceInputButton.setText(status);
        voiceInputButton.setTextColor(ContextCompat.getColor(getActivity(), R.color.color_on_primary));
        voiceInputButton.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(getActivity(), backgroundColor)
        ));
        showInputMessage(status);
    }

    private void finishVoiceHold(boolean cancelled) {
        voiceCancelPending = false;
        if (cancelled) {
            viewModel.cancelVoiceRecording();
            progressBar.setVisibility(View.GONE);
            setInputActionsEnabled(true);
            showInputMessage(getString(R.string.voice_record_cancelled));
            return;
        }
        renderVoiceProcessingState();
        viewModel.stopVoiceRecording();
    }

    private void persistImageReadPermission(Intent data, Uri imageUri) {
        if (getActivity() == null) {
            return;
        }
        int flags = data.getFlags();
        boolean canRead = (flags & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0;
        boolean canPersist = (flags & Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0;
        if (!canRead || !canPersist) {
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
            setInputActionsEnabled(false);
            messageText.setVisibility(View.GONE);
            return;
        }
        progressBar.setVisibility(View.GONE);
        setInputActionsEnabled(true);
        if (result.getStatus() == AppResult.Status.SUCCESS) {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openConfirmPage(result.getData());
            }
            return;
        }
        showInputMessage(result.getMessage() == null
                ? getString(R.string.input_analyze_error)
                : result.getMessage());
    }

    private void renderVoiceRecordingResult(AppResult<Uri> result) {
        if (result.getStatus() == AppResult.Status.LOADING) {
            if (holdToTalkController != null && holdToTalkController.isTracking()) {
                progressBar.setVisibility(View.GONE);
                setNonVoiceInputActionsEnabled(false);
                voiceInputButton.setEnabled(true);
                showInputMessage(getString(R.string.voice_record_starting));
            } else {
                progressBar.setVisibility(View.VISIBLE);
                setInputActionsEnabled(false);
                renderVoiceProcessingState();
            }
            return;
        }
        if (result.getStatus() == AppResult.Status.STREAMING) {
            progressBar.setVisibility(View.GONE);
            setNonVoiceInputActionsEnabled(false);
            voiceInputButton.setEnabled(true);
            return;
        }
        if (holdToTalkController != null) {
            holdToTalkController.reset();
        }
        progressBar.setVisibility(View.GONE);
        setInputActionsEnabled(true);
        if (result.getStatus() == AppResult.Status.ERROR) {
            showInputMessage(result.getMessage() == null
                    ? getString(R.string.voice_record_failed)
                    : result.getMessage());
        }
    }

    private void setInputActionsEnabled(boolean enabled) {
        setNonVoiceInputActionsEnabled(enabled);
        voiceInputButton.setEnabled(enabled);
        if (enabled) {
            resetVoiceButton();
        }
    }

    private void setNonVoiceInputActionsEnabled(boolean enabled) {
        analyzeButton.setEnabled(enabled);
        uploadImageButton.setEnabled(enabled);
        audioFileButton.setEnabled(enabled);
    }

    private void renderVoiceProcessingState() {
        voiceInputButton.setText(R.string.voice_hold_processing);
        voiceInputButton.setTextColor(ContextCompat.getColor(getActivity(), R.color.color_primary));
        voiceInputButton.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(getActivity(), R.color.color_primary_soft)
        ));
        showInputMessage(getString(R.string.voice_hold_processing));
    }

    private void resetVoiceButton() {
        voiceInputButton.setText(R.string.voice_hold_idle);
        voiceInputButton.setTextColor(ContextCompat.getColor(getActivity(), R.color.color_primary));
        voiceInputButton.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(getActivity(), R.color.color_primary_soft)
        ));
    }

    private void showInputMessage(String message) {
        messageText.setText(message);
        messageText.setVisibility(View.VISIBLE);
    }
}
