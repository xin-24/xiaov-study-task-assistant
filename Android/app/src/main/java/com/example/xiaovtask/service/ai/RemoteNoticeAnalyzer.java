package com.example.xiaovtask.service.ai;

import android.content.Context;
import android.net.Uri;
import android.util.Log;
import android.webkit.MimeTypeMap;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.service.auth.AuthHeaderProvider;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.BackendUrlProvider;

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
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Pattern;

public class RemoteNoticeAnalyzer implements NoticeAnalyzer {
    private static final String TAG = "RemoteNoticeAnalyzer";
    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 30_000;
    private static final int ASR_READ_TIMEOUT_MS = 150_000;

    private final AppExecutors appExecutors;
    private final Context appContext;
    private final BackendUrlProvider backendUrlProvider;
    private final AuthHeaderProvider authHeaderProvider;
    private final List<String> recognizeTextUrls;
    private final List<String> recognizeImageUrls;
    private final List<String> recognizeAudioUrls;
    private final Pattern datePattern = Pattern.compile(
            "(\\d{4}[年\\-/.])?\\d{1,2}[月\\-/.]\\d{1,2}|明天|后天|大后天|今天|今晚|下周[一二三四五六日天1-7]|本周[一二三四五六日天1-7]|周[一二三四五六日天1-7]|星期[一二三四五六日天1-7]"
    );
    private final Pattern timePattern = Pattern.compile(
            "\\d{1,2}\\s*[:：]\\s*\\d{1,2}|\\d{1,2}\\s*(点|时)"
    );

    public RemoteNoticeAnalyzer(
            Context context,
            AppExecutors appExecutors,
            BackendUrlProvider backendUrlProvider,
            AuthHeaderProvider authHeaderProvider
    ) {
        this.appExecutors = appExecutors;
        this.appContext = context.getApplicationContext();
        this.backendUrlProvider = backendUrlProvider;
        this.authHeaderProvider = authHeaderProvider;
        this.recognizeTextUrls = buildRecognizeUrls(AppConstants.NOTICE_RECOGNIZE_PATH);
        this.recognizeImageUrls = buildRecognizeUrls(AppConstants.NOTICE_RECOGNIZE_IMAGE_PATH);
        this.recognizeAudioUrls = buildRecognizeUrls(AppConstants.NOTICE_RECOGNIZE_AUDIO_PATH);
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

    @Override
    public void analyzeNoticeAudio(Uri audioUri, AppCallback<RecognitionResult> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.networkIO(() -> requestAudioRecognition(audioUri, callback));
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

    private void requestAudioRecognition(Uri audioUri, AppCallback<RecognitionResult> callback) {
        Exception lastConnectionException = null;
        for (String recognizeUrl : recognizeAudioUrls) {
            try {
                Log.d(TAG, "Requesting notice audio recognition: " + recognizeUrl);
                if (requestAudioRecognitionFromUrl(recognizeUrl, audioUri, callback)) {
                    return;
                }
            } catch (Exception exception) {
                Log.e(TAG, "Notice audio recognition request failed: " + recognizeUrl, exception);
                lastConnectionException = exception;
            }
        }
        Exception failure = lastConnectionException;
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(
                "无法上传音频到任务识别后端，请确认 Python 服务已启动",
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
            authHeaderProvider.applyTo(connection);

            writeBody(connection, buildRequestBody(rawText));
            int responseCode = connection.getResponseCode();
            authHeaderProvider.handleResponseCode(responseCode);
            String responseBody = readBody(responseCode >= 200 && responseCode < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream());
            if (responseCode >= 200 && responseCode < 300) {
                RecognitionResult result = parseRecognitionResult(rawText, "文字输入通知", responseBody);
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
            authHeaderProvider.applyTo(connection);

            writeBinaryBody(connection, imageUri);
            int responseCode = connection.getResponseCode();
            authHeaderProvider.handleResponseCode(responseCode);
            String responseBody = readBody(responseCode >= 200 && responseCode < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream());
            if (responseCode >= 200 && responseCode < 300) {
                RecognitionResult result = parseRecognitionResult("图片通知", "图片通知（OCR截图）", responseBody);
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

    private boolean requestAudioRecognitionFromUrl(
            String recognizeUrl,
            Uri audioUri,
            AppCallback<RecognitionResult> callback
    ) throws Exception {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(recognizeUrl);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(ASR_READ_TIMEOUT_MS);
            connection.setDoOutput(true);
            connection.setChunkedStreamingMode(0);
            connection.setRequestProperty("Content-Type", resolveAudioContentType(audioUri));
            connection.setRequestProperty("Accept", "application/json");
            authHeaderProvider.applyTo(connection);

            writeBinaryBody(connection, audioUri);
            int responseCode = connection.getResponseCode();
            authHeaderProvider.handleResponseCode(responseCode);
            String responseBody = readBody(responseCode >= 200 && responseCode < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream());
            if (responseCode >= 200 && responseCode < 300) {
                RecognitionResult result = parseRecognitionResult("语音通知", "语音通知（ASR转写）", responseBody);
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

    private String resolveAudioContentType(Uri audioUri) {
        String contentType = appContext.getContentResolver().getType(audioUri);
        if (contentType != null && contentType.startsWith("audio/")) {
            return contentType;
        }
        String extension = MimeTypeMap.getFileExtensionFromUrl(audioUri.toString());
        if (extension != null && !extension.isEmpty()) {
            String guessedType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.toLowerCase());
            if (guessedType != null && guessedType.startsWith("audio/")) {
                return guessedType;
            }
        }
        return "audio/wav";
    }

    private List<String> buildRecognizeUrls(String path) {
        return backendUrlProvider.buildUrls(path);
    }

    private String buildRequestBody(String rawText) throws Exception {
        return new JSONObject()
                .put("raw_text", rawText == null ? "" : rawText.trim())
                .toString();
    }

    private RecognitionResult parseRecognitionResult(
            String fallbackRawText,
            String fallbackSourceType,
            String responseBody
    ) throws Exception {
        JSONObject jsonObject = new JSONObject(responseBody);
        RecognitionResult result = new RecognitionResult();
        String rawText = jsonObject.optString("raw_text", fallbackRawText);
        long deadline = jsonObject.optLong("deadline", 0L);
        result.setRawText(rawText);
        result.setTitle(jsonObject.optString("title", ""));
        result.setSubject(jsonObject.optString("subject", ""));
        result.setDeadline(deadline);
        result.setReminderBeforeMinutes(jsonObject.optInt("reminder_before_minutes", 60));
        result.setSourceType(jsonObject.optString("source_type", fallbackSourceType));
        result.setEvidenceText(readEvidenceText(jsonObject.optString("evidence_text", ""), rawText));
        result.setAiInference(readAiInference(jsonObject.optString("ai_inference", ""), deadline));
        String submitEntry = jsonObject.optString("submit_entry", "").trim();
        boolean deadlineTimeDefaulted = jsonObject.has("deadline_time_defaulted")
                ? jsonObject.optBoolean("deadline_time_defaulted")
                : shouldDefaultDeadlineTime(rawText);
        boolean submitEntryMissing = jsonObject.has("submit_entry_missing")
                ? jsonObject.optBoolean("submit_entry_missing")
                : submitEntry.isEmpty();
        result.setSubmitEntry(submitEntry);
        result.setDeadlineTimeDefaulted(deadlineTimeDefaulted);
        result.setSubmitEntryMissing(submitEntryMissing);
        result.setClarificationQuestions(readClarificationQuestions(
                jsonObject.optJSONArray("clarification_questions"),
                deadlineTimeDefaulted,
                submitEntryMissing
        ));
        result.setSuggestedSubtasks(readStringList(jsonObject.optJSONArray("suggested_subtasks")));
        // 置信度：保留原始JSON对象字符串
        JSONObject confidenceObj = jsonObject.optJSONObject("confidence");
        if (confidenceObj != null) {
            result.setConfidenceJson(confidenceObj.toString());
        }
        // 材料清单
        result.setMaterials(readStringList(jsonObject.optJSONArray("materials")));
        // 紧急程度
        result.setUrgency(jsonObject.optString("urgency", "normal"));
        return result;
    }

    private String readEvidenceText(String evidenceText, String rawText) {
        String normalizedEvidence = evidenceText == null ? "" : evidenceText.trim();
        if (!normalizedEvidence.isEmpty()) {
            return trimToLength(normalizedEvidence, 80);
        }
        return trimToLength(rawText == null ? "" : rawText.trim(), 80);
    }

    private String readAiInference(String aiInference, long deadline) {
        String normalizedInference = aiInference == null ? "" : aiInference.trim();
        if (!normalizedInference.isEmpty()) {
            return trimToLength(normalizedInference, 80);
        }
        if (deadline <= 0) {
            return "";
        }
        SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        formatter.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        return "DDL = " + formatter.format(new Date(deadline));
    }

    private String trimToLength(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private List<String> readClarificationQuestions(
            JSONArray jsonArray,
            boolean deadlineTimeDefaulted,
            boolean submitEntryMissing
    ) {
        List<String> questions = readStringList(jsonArray);
        if (deadlineTimeDefaulted) {
            addIfAbsent(questions, "未识别到具体提交时间，是否默认当天 23:59？");
        }
        if (submitEntryMissing) {
            addIfAbsent(questions, "未识别到提交入口，是否稍后补充？");
        }
        return questions;
    }

    private void addIfAbsent(List<String> values, String value) {
        if (!values.contains(value)) {
            values.add(value);
        }
    }

    private boolean shouldDefaultDeadlineTime(String rawText) {
        if (rawText == null || rawText.trim().isEmpty()) {
            return false;
        }
        return datePattern.matcher(rawText).find() && !timePattern.matcher(rawText).find();
    }

    private List<String> readStringList(JSONArray jsonArray) {
        List<String> values = new ArrayList<>();
        if (jsonArray == null) {
            return values;
        }
        for (int i = 0; i < jsonArray.length(); i++) {
            String value = jsonArray.optString(i, "").trim();
            if (!value.isEmpty()) {
                values.add(value);
            }
        }
        return values;
    }

    private void writeBody(HttpURLConnection connection, String body) throws Exception {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        try (OutputStream outputStream = connection.getOutputStream()) {
            outputStream.write(bytes);
        }
    }

    private void writeBinaryBody(HttpURLConnection connection, Uri contentUri) throws Exception {
        try (
                InputStream inputStream = appContext.getContentResolver().openInputStream(contentUri);
                OutputStream outputStream = connection.getOutputStream()
        ) {
            if (inputStream == null) {
                throw new IOException("无法读取选择的文件");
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
