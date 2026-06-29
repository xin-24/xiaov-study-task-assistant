package com.example.xiaovtask.service.auth;

import android.content.Context;
import android.util.Log;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.model.AuthSession;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.BackendUrlProvider;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class RemoteAuthService implements AuthService {
    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 30_000;

    private final Context appContext;
    private final AppExecutors appExecutors;
    private final BackendUrlProvider backendUrlProvider;

    public RemoteAuthService(
            Context context,
            AppExecutors appExecutors,
            BackendUrlProvider backendUrlProvider
    ) {
        this.appContext = context.getApplicationContext();
        this.appExecutors = appExecutors;
        this.backendUrlProvider = backendUrlProvider;
    }

    @Override
    public void register(
            String username,
            String password,
            String inviteCode,
            AppCallback<AuthSession> callback
    ) {
        JSONObject body = new JSONObject();
        try {
            body.put("username", username);
            body.put("password", password);
            body.put("invite_code", inviteCode);
        } catch (Exception exception) {
            callback.onResult(AppResult.error(appContext.getString(R.string.auth_request_error), exception));
            return;
        }
        request(AppConstants.AUTH_REGISTER_PATH, body.toString(), callback);
    }

    @Override
    public void login(String username, String password, AppCallback<AuthSession> callback) {
        JSONObject body = new JSONObject();
        try {
            body.put("username", username);
            body.put("password", password);
        } catch (Exception exception) {
            callback.onResult(AppResult.error(appContext.getString(R.string.auth_request_error), exception));
            return;
        }
        request(AppConstants.AUTH_LOGIN_PATH, body.toString(), callback);
    }

    private void request(String path, String body, AppCallback<AuthSession> callback) {
        appExecutors.networkIO(() -> {
            Exception lastException = null;
            List<String> urls = backendUrlProvider.buildUrls(path);
            for (String requestUrl : urls) {
                try {
                    if (requestFromUrl(requestUrl, body, callback)) {
                        return;
                    }
                } catch (Exception exception) {
                    Log.e(AppConstants.TAG, "Authentication request failed: " + requestUrl, exception);
                    lastException = exception;
                }
            }
            Exception failure = lastException;
            appExecutors.mainThread(() -> callback.onResult(AppResult.error(
                    appContext.getString(R.string.auth_backend_unreachable),
                    failure
            )));
        });
    }

    private boolean requestFromUrl(
            String requestUrl,
            String body,
            AppCallback<AuthSession> callback
    ) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(requestUrl).openConnection();
            configureConnection(connection);
            writeBody(connection, body);
            int responseCode = connection.getResponseCode();
            String responseBody = readBody(responseCode >= 200 && responseCode < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream());
            if (responseCode >= 200 && responseCode < 300) {
                AuthSession session = parseSession(responseBody);
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(session)));
            } else {
                String message = parseError(responseBody, responseCode);
                appExecutors.mainThread(() -> callback.onResult(AppResult.error(message, null)));
            }
            return true;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private void configureConnection(HttpURLConnection connection) throws Exception {
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        connection.setRequestProperty("Accept", "application/json");
    }

    private void writeBody(HttpURLConnection connection, String body) throws Exception {
        try (OutputStream outputStream = connection.getOutputStream()) {
            outputStream.write(body.getBytes(StandardCharsets.UTF_8));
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

    private AuthSession parseSession(String responseBody) throws Exception {
        JSONObject response = new JSONObject(responseBody);
        JSONObject user = response.getJSONObject("user");
        long expiresInSeconds = response.getLong("expires_in");
        return new AuthSession(
                response.getString("access_token"),
                response.optString("token_type", "bearer"),
                System.currentTimeMillis() + expiresInSeconds * 1000L,
                user.getLong("id"),
                user.getString("username")
        );
    }

    private String parseError(String responseBody, int responseCode) {
        try {
            String detail = new JSONObject(responseBody).optString("detail", "").trim();
            if (!detail.isEmpty()) {
                return detail;
            }
        } catch (Exception ignored) {
            // Fall through to a localized generic HTTP error.
        }
        return appContext.getString(R.string.auth_http_error, responseCode);
    }
}
