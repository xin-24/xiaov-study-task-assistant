package com.example.xiaovtask.service.auth;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.model.AuthSession;

/** Stores only the backend session; passwords are never persisted on the device. */
public class AuthSessionStore {
    private final Context appContext;

    public AuthSessionStore(Context context) {
        appContext = context.getApplicationContext();
    }

    public void save(AuthSession session) {
        preferences().edit()
                .putString(AppConstants.AUTH_ACCESS_TOKEN_KEY, session.getAccessToken())
                .putString(AppConstants.AUTH_TOKEN_TYPE_KEY, session.getTokenType())
                .putLong(AppConstants.AUTH_EXPIRES_AT_KEY, session.getExpiresAt())
                .putLong(AppConstants.AUTH_USER_ID_KEY, session.getUserId())
                .putString(AppConstants.AUTH_USERNAME_KEY, session.getUsername())
                .apply();
    }

    public AuthSession getActiveSession() {
        SharedPreferences preferences = preferences();
        String accessToken = preferences.getString(AppConstants.AUTH_ACCESS_TOKEN_KEY, null);
        long expiresAt = preferences.getLong(AppConstants.AUTH_EXPIRES_AT_KEY, 0L);
        if (accessToken == null || accessToken.trim().isEmpty()
                || expiresAt <= System.currentTimeMillis()) {
            clear();
            return null;
        }
        return new AuthSession(
                accessToken,
                preferences.getString(AppConstants.AUTH_TOKEN_TYPE_KEY, "bearer"),
                expiresAt,
                preferences.getLong(AppConstants.AUTH_USER_ID_KEY, -1L),
                preferences.getString(AppConstants.AUTH_USERNAME_KEY, "")
        );
    }

    public String getAccessToken() {
        AuthSession session = getActiveSession();
        return session == null ? null : session.getAccessToken();
    }

    public void clear() {
        preferences().edit().clear().apply();
    }

    private SharedPreferences preferences() {
        return appContext.getSharedPreferences(AppConstants.AUTH_PREFERENCES, Context.MODE_PRIVATE);
    }
}
