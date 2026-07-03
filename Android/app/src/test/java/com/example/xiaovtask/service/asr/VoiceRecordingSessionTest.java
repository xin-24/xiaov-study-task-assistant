package com.example.xiaovtask.service.asr;

import android.net.Uri;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.AvailabilityResult;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VoiceRecordingSessionTest {
    @Test
    public void startStopAndCompletionHaveOneSharedStateFlow() {
        FakeVoiceRecorder recorder = new FakeVoiceRecorder();
        VoiceRecordingSession session = new VoiceRecordingSession(recorder);
        List<AppResult.Status> statuses = new ArrayList<>();

        session.start(result -> statuses.add(result.getStatus()));
        recorder.emit(AppResult.loading());
        recorder.emit(AppResult.streaming(null));

        assertTrue(session.isRecording());
        session.stop();
        session.stop();
        recorder.emit(AppResult.success(null));

        assertEquals(1, recorder.stopCount);
        assertFalse(session.isRecording());
        assertEquals(
                java.util.Arrays.asList(
                        AppResult.Status.LOADING,
                        AppResult.Status.STREAMING,
                        AppResult.Status.LOADING,
                        AppResult.Status.SUCCESS
                ),
                statuses
        );
    }

    @Test
    public void cancelIgnoresLateRecorderResult() {
        FakeVoiceRecorder recorder = new FakeVoiceRecorder();
        VoiceRecordingSession session = new VoiceRecordingSession(recorder);
        List<AppResult.Status> statuses = new ArrayList<>();

        session.start(result -> statuses.add(result.getStatus()));
        recorder.emit(AppResult.streaming(null));
        session.cancel();
        recorder.emit(AppResult.error("late failure", null));

        assertEquals(1, recorder.cancelCount);
        assertFalse(session.isRecording());
        assertEquals(
                java.util.Collections.singletonList(AppResult.Status.STREAMING),
                statuses
        );
    }

    @Test
    public void releaseWhileRecorderIsStartingStillRequestsStop() {
        FakeVoiceRecorder recorder = new FakeVoiceRecorder();
        VoiceRecordingSession session = new VoiceRecordingSession(recorder);
        List<AppResult.Status> statuses = new ArrayList<>();

        session.start(result -> statuses.add(result.getStatus()));
        recorder.emit(AppResult.loading());
        session.stop();
        recorder.emit(AppResult.streaming(null));
        recorder.emit(AppResult.error("too short", null));

        assertEquals(1, recorder.stopCount);
        assertFalse(session.isRecording());
        assertEquals(
                java.util.Arrays.asList(
                        AppResult.Status.LOADING,
                        AppResult.Status.LOADING,
                        AppResult.Status.ERROR
                ),
                statuses
        );
    }

    @Test
    public void cancelledRecordingCannotDeliverIntoNextSession() {
        FakeVoiceRecorder recorder = new FakeVoiceRecorder();
        VoiceRecordingSession session = new VoiceRecordingSession(recorder);
        List<AppResult.Status> statuses = new ArrayList<>();

        session.start(result -> statuses.add(result.getStatus()));
        AppCallback<Uri> cancelledCallback = recorder.recordingCallback;
        session.cancel();
        session.start(result -> statuses.add(result.getStatus()));
        cancelledCallback.onResult(AppResult.error("late failure", null));
        recorder.emit(AppResult.streaming(null));

        assertTrue(session.isRecording());
        assertEquals(java.util.Collections.singletonList(AppResult.Status.STREAMING), statuses);
    }

    private static class FakeVoiceRecorder implements VoiceRecorder {
        private AppCallback<Uri> recordingCallback;
        private int stopCount;
        private int cancelCount;

        @Override
        public void checkAvailability(AppCallback<AvailabilityResult> callback) {
            callback.onResult(AppResult.success(AvailabilityResult.available()));
        }

        @Override
        public void startRecording(AppCallback<Uri> callback) {
            recordingCallback = callback;
        }

        @Override
        public void stopRecording(AppCallback<Boolean> callback) {
            stopCount++;
            callback.onResult(AppResult.success(true));
        }

        @Override
        public void cancelRecording(AppCallback<Boolean> callback) {
            cancelCount++;
            callback.onResult(AppResult.success(true));
        }

        private void emit(AppResult<Uri> result) {
            recordingCallback.onResult(result);
        }
    }
}
