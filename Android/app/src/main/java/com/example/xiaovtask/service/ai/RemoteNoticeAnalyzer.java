package com.example.xiaovtask.service.ai;

import android.util.Log;

import com.example.xiaovtask.BuildConfig;
import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.util.AppExecutors;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class RemoteNoticeAnalyzer implements NoticeAnalyzer {
    private static final String TAG = "RemoteNoticeAnalyzer";
    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 30_000;

    private final AppExecutors appExecutors;
    private final List<String> recognizeUrls;

    public RemoteNoticeAnalyzer(AppExecutors appExecutors) {
        this.appExecutors = appExecutors;
        this.recognizeUrls = buildRecognizeUrls();
    }

    @Override
    public void analyzeNotice(String rawText, AppCallback<RecognitionResult> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.networkIO(() -> requestRecognition(rawText, callback));
    }

    private void requestRecognition(String rawText, AppCallback<RecognitionResult> callback) {
        Exception lastConnectionException = null;
        for (String recognizeUrl : recognizeUrls) {
            try {
                Log.d(TAG, "Requesting notice recognition: " + recognizeUrl);
                if (requestRecognitionFromUrl(recognizeUrl, rawText, callback)) {
                    return;
                }
            } catch (Exception exception) {
                Log.e(TAG, "Notice recognition request failed: " + recognizeUrl, exception);
                lastConnectionException = exception;
            }
        }
        Exception failure = lastConnectionException;
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(
                "无法连接任务识别后端，请确认 Python 服务已启动，并已执行 adb reverse tcp:8000 tcp:8000",
                failure
        )));
    }

    private boolean requestRecognitionFromUrl(
            String recognizeUrl,
            String rawText,
            AppCallback<RecognitionResult> callback
    ) throws Exception {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(recognizeUrl);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");

            writeBody(connection, buildRequestBody(rawText));
            int responseCode = connection.getResponseCode();
            String responseBody = readBody(responseCode >= 200 && responseCode < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream());
            if (responseCode >= 200 && responseCode < 300) {
                RecognitionResult result = parseRecognitionResult(rawText, responseBody);
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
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

    private List<String> buildRecognizeUrls() {
        List<String> urls = new ArrayList<>();
        addRecognizeUrl(urls, BuildConfig.BACKEND_REVERSE_BASE_URL);
        addRecognizeUrl(urls, BuildConfig.BACKEND_BASE_URL);
        addRecognizeUrl(urls, BuildConfig.BACKEND_LAN_BASE_URL);
        return urls;
    }

    private void addRecognizeUrl(List<String> urls, String baseUrl) {
        if (baseUrl == null || baseUrl.trim().isEmpty()) {
            return;
        }
        String recognizeUrl = baseUrl.trim()
                + AppConstants.API_PREFIX
                + AppConstants.NOTICE_RECOGNIZE_PATH;
        if (!urls.contains(recognizeUrl)) {
            urls.add(recognizeUrl);
        }
    }

    private String buildRequestBody(String rawText) throws Exception {
        return new JSONObject()
                .put("raw_text", rawText == null ? "" : rawText.trim())
                .toString();
    }

    private RecognitionResult parseRecognitionResult(String fallbackRawText, String responseBody) throws Exception {
        JSONObject jsonObject = new JSONObject(responseBody);
        RecognitionResult result = new RecognitionResult();
        result.setRawText(jsonObject.optString("raw_text", fallbackRawText));
        result.setTitle(jsonObject.optString("title", ""));
        result.setSubject(jsonObject.optString("subject", ""));
        result.setDeadline(jsonObject.optLong("deadline", 0L));
        result.setReminderBeforeMinutes(jsonObject.optInt("reminder_before_minutes", 60));
        result.setSuggestedSubtasks(readSubtasks(jsonObject.optJSONArray("suggested_subtasks")));
        return result;
    }

    private List<String> readSubtasks(JSONArray jsonArray) {
        List<String> subtasks = new ArrayList<>();
        if (jsonArray == null) {
            return subtasks;
        }
        for (int i = 0; i < jsonArray.length(); i++) {
            String subtask = jsonArray.optString(i, "").trim();
            if (!subtask.isEmpty()) {
                subtasks.add(subtask);
            }
        }
        return subtasks;
    }

    private void writeBody(HttpURLConnection connection, String body) throws Exception {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        try (OutputStream outputStream = connection.getOutputStream()) {
            outputStream.write(bytes);
        }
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
            String detail = new JSONObject(responseBody).optString("detail", "");
            if (!detail.trim().isEmpty()) {
                return detail;
            }
        } catch (Exception ignored) {
            // Use the generic HTTP message below.
        }
        return "任务识别请求失败，HTTP " + responseCode;
    }
}
