package com.example.xiaovtask.service.asr;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.net.Uri;
import android.util.Log;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.model.AvailabilityResult;
import com.example.xiaovtask.util.AppExecutors;

import java.io.File;
import java.io.RandomAccessFile;

public class PcmVoiceRecorder implements VoiceRecorder {
    private static final int MAX_RECORDING_SECONDS = 60;
    private static final int BYTES_PER_SAMPLE = PcmWavFile.BITS_PER_SAMPLE / 8;
    private static final int MAX_PCM_BYTES = PcmWavFile.SAMPLE_RATE_HZ
            * PcmWavFile.CHANNEL_COUNT * BYTES_PER_SAMPLE * MAX_RECORDING_SECONDS;
    private static final int MIN_PCM_BYTES = PcmWavFile.SAMPLE_RATE_HZ * BYTES_PER_SAMPLE / 2;
    private static final String OUTPUT_FILE_NAME = "xiaov-voice-input.wav";

    private final Object stateLock = new Object();
    private final Context appContext;
    private final AppExecutors appExecutors;
    private boolean recordingActive;
    private boolean stopRequested;
    private boolean cancelRequested;
    private AudioRecord activeAudioRecord;

    public PcmVoiceRecorder(Context context, AppExecutors appExecutors) {
        appContext = context.getApplicationContext();
        this.appExecutors = appExecutors;
    }

    @Override
    public void checkAvailability(AppCallback<AvailabilityResult> callback) {
        appExecutors.networkIO(() -> {
            AvailabilityResult availability = resolveAvailability();
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(availability)));
        });
    }

    @Override
    public void startRecording(AppCallback<Uri> callback) {
        if (!reserveRecording()) {
            notifyError(callback, appContext.getString(R.string.voice_record_already_active), null);
            return;
        }
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.networkIO(() -> captureAudio(callback));
    }

    @Override
    public void stopRecording(AppCallback<Boolean> callback) {
        requestCaptureEnd(false, callback);
    }

    @Override
    public void cancelRecording(AppCallback<Boolean> callback) {
        requestCaptureEnd(true, callback);
    }

    @SuppressLint("MissingPermission")
    private void captureAudio(AppCallback<Uri> callback) {
        AvailabilityResult availability = resolveAvailability();
        if (availability.getStatus() != AvailabilityResult.Status.AVAILABLE) {
            notifyError(callback, availability.getMessage(), null);
            clearRecordingState();
            return;
        }

        File outputFile = new File(appContext.getCacheDir(), OUTPUT_FILE_NAME);
        AudioRecord audioRecord = null;
        try (RandomAccessFile output = new RandomAccessFile(outputFile, "rw")) {
            PcmWavFile.initialize(output);
            audioRecord = createAudioRecord();
            setActiveAudioRecord(audioRecord);
            if (isStopRequested()) {
                if (isCancelRequested()) {
                    outputFile.delete();
                    notifyEmpty(callback);
                    return;
                }
                throw new IllegalStateException(appContext.getString(R.string.voice_record_too_short));
            }
            audioRecord.startRecording();
            if (audioRecord.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                throw new IllegalStateException(appContext.getString(R.string.voice_record_start_failed));
            }
            appExecutors.mainThread(() -> callback.onResult(AppResult.streaming(null)));
            long pcmByteCount = readPcm(audioRecord, output);
            boolean cancelled = isCancelRequested();
            if (cancelled) {
                outputFile.delete();
                notifyEmpty(callback);
                return;
            }
            if (pcmByteCount < MIN_PCM_BYTES) {
                outputFile.delete();
                notifyError(callback, appContext.getString(R.string.voice_record_too_short), null);
                return;
            }
            PcmWavFile.finalizeHeader(output, pcmByteCount);
            Uri recordingUri = Uri.fromFile(outputFile);
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(recordingUri)));
        } catch (Exception exception) {
            outputFile.delete();
            Log.e(AppConstants.TAG, "Direct voice recording failed", exception);
            notifyError(callback, resolveRecordingError(exception), exception);
        } finally {
            releaseAudioRecord(audioRecord);
            clearRecordingState();
        }
    }

    private AudioRecord createAudioRecord() {
        int minBufferSize = AudioRecord.getMinBufferSize(
                PcmWavFile.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
        );
        if (minBufferSize <= 0) {
            throw new IllegalStateException(appContext.getString(R.string.voice_record_unavailable));
        }
        int bufferSize = Math.max(minBufferSize, 4096);
        AudioRecord audioRecord = new AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                PcmWavFile.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
        );
        if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
            audioRecord.release();
            throw new IllegalStateException(appContext.getString(R.string.voice_record_unavailable));
        }
        return audioRecord;
    }

    private long readPcm(AudioRecord audioRecord, RandomAccessFile output) throws Exception {
        int minBufferSize = AudioRecord.getMinBufferSize(
                PcmWavFile.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
        );
        byte[] buffer = new byte[Math.max(minBufferSize, 4096)];
        long pcmByteCount = 0L;
        while (!isStopRequested() && pcmByteCount < MAX_PCM_BYTES) {
            int bytesToRead = (int) Math.min(buffer.length, MAX_PCM_BYTES - pcmByteCount);
            int bytesRead = audioRecord.read(buffer, 0, bytesToRead);
            if (bytesRead > 0) {
                output.write(buffer, 0, bytesRead);
                pcmByteCount += bytesRead;
            } else if (bytesRead < 0 && !isStopRequested()) {
                throw new IllegalStateException(appContext.getString(R.string.voice_record_failed));
            }
        }
        return pcmByteCount;
    }

    private void requestCaptureEnd(boolean cancel, AppCallback<Boolean> callback) {
        appExecutors.networkIO(() -> {
            AudioRecord audioRecord;
            synchronized (stateLock) {
                if (!recordingActive) {
                    appExecutors.mainThread(() -> callback.onResult(AppResult.success(false)));
                    return;
                }
                stopRequested = true;
                cancelRequested = cancelRequested || cancel;
                audioRecord = activeAudioRecord;
            }
            stopAudioRecord(audioRecord);
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(true)));
        });
    }

    private AvailabilityResult resolveAvailability() {
        if (!appContext.getPackageManager().hasSystemFeature(PackageManager.FEATURE_MICROPHONE)) {
            return new AvailabilityResult(
                    AvailabilityResult.Status.FEATURE_UNAVAILABLE,
                    null,
                    appContext.getString(R.string.voice_record_unavailable)
            );
        }
        if (appContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            return new AvailabilityResult(
                    AvailabilityResult.Status.PERMISSION_DENIED,
                    Manifest.permission.RECORD_AUDIO,
                    appContext.getString(R.string.voice_record_permission_denied)
            );
        }
        return AvailabilityResult.available();
    }

    private boolean reserveRecording() {
        synchronized (stateLock) {
            if (recordingActive) {
                return false;
            }
            recordingActive = true;
            stopRequested = false;
            cancelRequested = false;
            activeAudioRecord = null;
            return true;
        }
    }

    private void setActiveAudioRecord(AudioRecord audioRecord) {
        synchronized (stateLock) {
            activeAudioRecord = audioRecord;
        }
    }

    private boolean isStopRequested() {
        synchronized (stateLock) {
            return stopRequested;
        }
    }

    private boolean isCancelRequested() {
        synchronized (stateLock) {
            return cancelRequested;
        }
    }

    private void clearRecordingState() {
        synchronized (stateLock) {
            recordingActive = false;
            stopRequested = false;
            cancelRequested = false;
            activeAudioRecord = null;
        }
    }

    private void stopAudioRecord(AudioRecord audioRecord) {
        if (audioRecord == null || audioRecord.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
            return;
        }
        try {
            audioRecord.stop();
        } catch (IllegalStateException exception) {
            Log.w(AppConstants.TAG, "Unable to stop direct voice recording immediately", exception);
        }
    }

    private void releaseAudioRecord(AudioRecord audioRecord) {
        if (audioRecord == null) {
            return;
        }
        stopAudioRecord(audioRecord);
        audioRecord.release();
    }

    private String resolveRecordingError(Exception exception) {
        String message = exception.getMessage();
        if (exception instanceof IllegalStateException
                && message != null
                && !message.trim().isEmpty()) {
            return message;
        }
        return appContext.getString(R.string.voice_record_failed);
    }

    private void notifyError(AppCallback<Uri> callback, String message, Throwable throwable) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(message, throwable)));
    }

    private void notifyEmpty(AppCallback<Uri> callback) {
        appExecutors.mainThread(() -> callback.onResult(
                AppResult.empty(appContext.getString(R.string.voice_record_cancelled))
        ));
    }
}
