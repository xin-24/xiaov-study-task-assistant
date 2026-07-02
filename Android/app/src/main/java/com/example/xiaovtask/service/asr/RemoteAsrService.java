package com.example.xiaovtask.service.asr;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.service.auth.AuthHeaderProvider;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.BackendUrlProvider;
import com.example.xiaovtask.util.ContentUriBodyWriter;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class RemoteAsrService implements AsrService {
    private static final String TAG = "RemoteAsrService";
    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 150_000;

    private final AppExecutors appExecutors;
    private final Context appContext;
    private final AuthHeaderProvider authHeaderProvider;
    private final ContentUriBodyWriter contentUriBodyWriter;
    private final List<String> transcribeUrls;

    public RemoteAsrService(
            Context context,
            AppExecutors appExecutors,
            BackendUrlProvider backendUrlProvider,
            AuthHeaderProvider authHeaderProvider
    ) {
        this.appExecutors = appExecutors;
        appContext = context.getApplicationContext();
        this.authHeaderProvider = authHeaderProvider;
        contentUriBodyWriter = new ContentUriBodyWriter(context);
        transcribeUrls = backendUrlProvider.buildUrls(AppConstants.ASR_TRANSCRIBE_PATH);
    }

    @Override
    public void transcribe(Uri audioUri, AppCallback<String> callback) {
        if (audioUri == null) {
            appExecutors.mainThread(() -> callback.onResult(AppResult.empty(
                    appContext.getString(R.string.asr_no_recording)
            )));
            return;
        }
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.networkIO(() -> requestTranscription(audioUri, callback));
    }

    private void requestTranscription(Uri audioUri, AppCallback<String> callback) {
        Exception lastConnectionException = null;
        for (String transcribeUrl : transcribeUrls) {
            try {
                Log.d(TAG, "Requesting ASR transcription: " + transcribeUrl);
                if (requestFromUrl(transcribeUrl, audioUri, callback)) {
                    return;
                }
            } catch (Exception exception) {
                Log.e(TAG, "ASR transcription request failed: " + transcribeUrl, exception);
                lastConnectionException = exception;
            }
        }
        Exception failure = lastConnectionException;
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(
                appContext.getString(R.string.asr_backend_unavailable),
                failure
        )));
    }

    private boolean requestFromUrl(
            String transcribeUrl,
            Uri audioUri,
            AppCallback<String> callback
    ) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(transcribeUrl).openConnection();
            configureConnection(connection, audioUri);
            try (OutputStream outputStream = connection.getOutputStream()) {
                contentUriBodyWriter.writeTo(audioUri, outputStream);
            }
            int responseCode = connection.getResponseCode();
            authHeaderProvider.handleResponseCode(responseCode);
            String responseBody = readBody(responseCode >= 200 && responseCode < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream());
            if (responseCode >= 200 && responseCode < 300) {
                String transcript = new JSONObject(responseBody).optString("text", "").trim();
                AppResult<String> result = transcript.isEmpty()
                        ? AppResult.empty(appContext.getString(R.string.asr_empty_transcript))
                        : AppResult.success(transcript);
                appExecutors.mainThread(() -> callback.onResult(result));
                return true;
            }
            String message = parseErrorMessage(responseBody, responseCode);
            appExecutors.mainThread(() -> callback.onResult(AppResult.error(message, null)));
            return true;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private void configureConnection(HttpURLConnection connection, Uri audioUri) throws Exception {
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setDoOutput(true);
        connection.setChunkedStreamingMode(0);
        connection.setRequestProperty(
                "Content-Type",
                contentUriBodyWriter.resolveContentType(audioUri, "audio/", "audio/wav")
        );
        connection.setRequestProperty("Accept", "application/json");
        authHeaderProvider.applyTo(connection);
    }

    private String readBody(InputStream inputStream) throws Exception {
        if (inputStream == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                inputStream,
                StandardCharsets.UTF_8
        ))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line);
            }
        }
        return builder.toString();
    }

    private String parseErrorMessage(String responseBody, int responseCode) {
        try {
            String detail = new JSONObject(responseBody).optString("detail", "").trim();
            if (!detail.isEmpty()) {
                return detail;
            }
        } catch (Exception ignored) {
            // Use the generic HTTP message below.
        }
        return appContext.getString(R.string.asr_request_failed, responseCode);
    }
}
