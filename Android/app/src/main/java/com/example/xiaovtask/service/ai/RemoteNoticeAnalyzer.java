package com.example.xiaovtask.service.ai;

import android.content.Context;
import android.net.Uri;
import android.util.Log;
import android.webkit.MimeTypeMap;

import com.example.xiaovtask.BuildConfig;
import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.util.AppExecutors;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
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
    private final Context appContext;
    private final List<String> recognizeTextUrls;
    private final List<String> recognizeImageUrls;

    public RemoteNoticeAnalyzer(Context context, AppExecutors appExecutors) {
        this.appExecutors = appExecutors;
        this.appContext = context.getApplicationContext();
        this.recognizeTextUrls = buildRecognizeUrls(AppConstants.NOTICE_RECOGNIZE_PATH);
        this.recognizeImageUrls = buildRecognizeUrls(AppConstants.NOTICE_RECOGNIZE_IMAGE_PATH);
    }

    @Override
    public void analyzeNotice(String rawText, AppCallback<RecognitionResult> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.networkIO(() -> requestTextRecognition(rawText, callback));
    }

    @Override
    public void analyzeNoticeImage(Uri imageUri, AppCallback<RecognitionResult> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.networkIO(() -> requestImageRecognition(imageUri, callback));
    }

    private void requestTextRecognition(String rawText, AppCallback<RecognitionResult> callback) {
        Exception lastConnectionException = null;
        for (String recognizeUrl : recognizeTextUrls) {
            try {
                Log.d(TAG, "Requesting notice recognition: " + recognizeUrl);
                if (requestTextRecognitionFromUrl(recognizeUrl, rawText, callback)) {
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

    private void requestImageRecognition(Uri imageUri, AppCallback<RecognitionResult> callback) {
        Exception lastConnectionException = null;
        for (String recognizeUrl : recognizeImageUrls) {
            try {
                Log.d(TAG, "Requesting notice image recognition: " + recognizeUrl);
                if (requestImageRecognitionFromUrl(recognizeUrl, imageUri, callback)) {
                    return;
                }
            } catch (Exception exception) {
                Log.e(TAG, "Notice image recognition request failed: " + recognizeUrl, exception);
                lastConnectionException = exception;
            }
        }
        Exception failure = lastConnectionException;
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(
                "无法上传图片到任务识别后端，请确认 Python 服务已启动，并已执行 adb reverse tcp:8000 tcp:8000",
                failure
        )));
    }

    private boolean requestTextRecognitionFromUrl(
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

    private boolean requestImageRecognitionFromUrl(
            String recognizeUrl,
            Uri imageUri,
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
            connection.setChunkedStreamingMode(0);
            connection.setRequestProperty("Content-Type", resolveImageContentType(imageUri));
            connection.setRequestProperty("Accept", "application/json");

            writeImageBody(connection, imageUri);
            int responseCode = connection.getResponseCode();
            String responseBody = readBody(responseCode >= 200 && responseCode < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream());
            if (responseCode >= 200 && responseCode < 300) {
                RecognitionResult result = parseRecognitionResult("图片通知", responseBody);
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

    private List<String> buildRecognizeUrls(String path) {
        List<String> urls = new ArrayList<>();
        addRecognizeUrl(urls, BuildConfig.BACKEND_REVERSE_BASE_URL, path);
        addRecognizeUrl(urls, BuildConfig.BACKEND_BASE_URL, path);
        addRecognizeUrl(urls, BuildConfig.BACKEND_LAN_BASE_URL, path);
        return urls;
    }

    private void addRecognizeUrl(List<String> urls, String baseUrl, String path) {
        if (baseUrl == null || baseUrl.trim().isEmpty()) {
            return;
        }
        String recognizeUrl = baseUrl.trim()
                + AppConstants.API_PREFIX
                + path;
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

    private void writeImageBody(HttpURLConnection connection, Uri imageUri) throws Exception {
        try (
                InputStream inputStream = appContext.getContentResolver().openInputStream(imageUri);
                OutputStream outputStream = connection.getOutputStream()
        ) {
            if (inputStream == null) {
                throw new IOException("无法读取选择的图片");
            }
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }
        }
    }

    private String resolveImageContentType(Uri imageUri) {
        String contentType = appContext.getContentResolver().getType(imageUri);
        if (contentType != null && contentType.startsWith("image/")) {
            return contentType;
        }
        String extension = MimeTypeMap.getFileExtensionFromUrl(imageUri.toString());
        if (extension != null && !extension.isEmpty()) {
            String guessedType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.toLowerCase());
            if (guessedType != null && guessedType.startsWith("image/")) {
                return guessedType;
            }
        }
        return "image/jpeg";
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
