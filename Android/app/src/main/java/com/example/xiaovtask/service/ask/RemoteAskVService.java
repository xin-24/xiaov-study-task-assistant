package com.example.xiaovtask.service.ask;

import android.util.Log;

import com.example.xiaovtask.BuildConfig;
import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.ChatRole;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.model.ChatMessage;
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

public class RemoteAskVService implements AskVService {
    private static final String TAG = "RemoteAskVService";
    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 60_000;
    private static final String DEFAULT_MODEL = "Volc-DeepSeek-V3.2";
    private static final String SYSTEM_PROMPT =
            "你是小V学习任务官，回答要围绕学习任务、截止时间、任务拆解和提醒建议。";

    private final AppExecutors appExecutors;
    private final List<String> chatUrls;

    public RemoteAskVService(AppExecutors appExecutors) {
        this.appExecutors = appExecutors;
        this.chatUrls = buildChatUrls();
    }

    @Override
    public void ask(List<ChatMessage> messages, AppCallback<String> callback) {
        appExecutors.networkIO(() -> requestAnswer(messages, callback));
    }

    private void requestAnswer(List<ChatMessage> messages, AppCallback<String> callback) {
        Exception lastConnectionException = null;
        for (String chatUrl : chatUrls) {
            try {
                Log.d(TAG, "Requesting XiaoV backend: " + chatUrl);
                if (requestAnswerFromUrl(chatUrl, messages, callback)) {
                    return;
                }
            } catch (Exception exception) {
                Log.e(TAG, "XiaoV backend request failed: " + chatUrl, exception);
                lastConnectionException = exception;
            }
        }
        Exception failure = lastConnectionException;
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(
                "无法连接小V后端，请确认 Python 服务已启动，且手机和电脑在同一网络",
                failure
        )));
    }

    private boolean requestAnswerFromUrl(
            String chatUrl,
            List<ChatMessage> messages,
            AppCallback<String> callback
    ) throws Exception {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(chatUrl);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");

            writeBody(connection, buildRequestBody(messages));
            int responseCode = connection.getResponseCode();
            if (responseCode >= 200 && responseCode < 300) {
                readStreamBody(connection.getInputStream(), callback);
                return true;
            }
            String responseBody = readBody(connection.getErrorStream());
            String message = parseErrorMessage(responseBody, responseCode);
            appExecutors.mainThread(() -> callback.onResult(AppResult.error(message, null)));
            return true;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private List<String> buildChatUrls() {
        List<String> urls = new ArrayList<>();
        addChatUrl(urls, BuildConfig.BACKEND_REVERSE_BASE_URL);
        addChatUrl(urls, BuildConfig.BACKEND_BASE_URL);
        addChatUrl(urls, BuildConfig.BACKEND_LAN_BASE_URL);
        return urls;
    }

    private void addChatUrl(List<String> urls, String baseUrl) {
        if (baseUrl == null || baseUrl.trim().isEmpty()) {
            return;
        }
        String chatUrl = baseUrl.trim()
                + AppConstants.API_PREFIX
                + AppConstants.ASK_V_CHAT_STREAM_PATH;
        if (!urls.contains(chatUrl)) {
            urls.add(chatUrl);
        }
    }

    private String buildRequestBody(List<ChatMessage> chatMessages) throws Exception {
        JSONArray messages = new JSONArray();
        messages.put(new JSONObject()
                .put("role", "system")
                .put("content", SYSTEM_PROMPT));
        if (chatMessages != null) {
            for (ChatMessage chatMessage : chatMessages) {
                if (!isSupportedRole(chatMessage.getRole())
                        || chatMessage.getContent() == null
                        || chatMessage.getContent().trim().isEmpty()) {
                    continue;
                }
                messages.put(new JSONObject()
                        .put("role", chatMessage.getRole())
                        .put("content", chatMessage.getContent()));
            }
        }
        return new JSONObject()
                .put("messages", messages)
                .put("model", DEFAULT_MODEL)
                .put("stream", true)
                .toString();
    }

    private boolean isSupportedRole(String role) {
        return ChatRole.USER.equals(role) || ChatRole.ASSISTANT.equals(role);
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

    private void readStreamBody(InputStream inputStream, AppCallback<String> callback) throws Exception {
        StringBuilder answerBuilder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                inputStream,
                StandardCharsets.UTF_8
        ))) {
            String line;
            while ((line = reader.readLine()) != null) {
                StreamEvent event = parseStreamEvent(line);
                if (event == null) {
                    continue;
                }
                if (event.error != null) {
                    appExecutors.mainThread(() -> callback.onResult(AppResult.error(event.error, null)));
                    return;
                }
                if (event.done) {
                    break;
                }
                if (event.content == null || event.content.isEmpty()) {
                    continue;
                }
                answerBuilder.append(event.content);
                String partialAnswer = answerBuilder.toString();
                appExecutors.mainThread(() -> callback.onResult(AppResult.streaming(partialAnswer)));
            }
        }
        String finalAnswer = answerBuilder.toString().trim();
        if (finalAnswer.isEmpty()) {
            finalAnswer = "小V暂时没有生成回答，请稍后再试。";
        }
        String answer = finalAnswer;
        appExecutors.mainThread(() -> callback.onResult(AppResult.success(answer)));
    }

    private StreamEvent parseStreamEvent(String line) throws Exception {
        String text = line == null ? "" : line.trim();
        if (text.isEmpty() || !text.startsWith("data:")) {
            return null;
        }
        String data = text.substring("data:".length()).trim();
        if ("[DONE]".equals(data)) {
            return StreamEvent.done();
        }
        JSONObject jsonObject = new JSONObject(data);
        String error = jsonObject.optString("error", "");
        if (!error.isEmpty()) {
            return StreamEvent.error(error);
        }
        return StreamEvent.content(jsonObject.optString("content", ""));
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
        return "小V后端请求失败，HTTP " + responseCode;
    }

    private static class StreamEvent {
        private final String content;
        private final String error;
        private final boolean done;

        private StreamEvent(String content, String error, boolean done) {
            this.content = content;
            this.error = error;
            this.done = done;
        }

        private static StreamEvent content(String content) {
            return new StreamEvent(content, null, false);
        }

        private static StreamEvent error(String error) {
            return new StreamEvent(null, error, false);
        }

        private static StreamEvent done() {
            return new StreamEvent(null, null, true);
        }
    }
}
