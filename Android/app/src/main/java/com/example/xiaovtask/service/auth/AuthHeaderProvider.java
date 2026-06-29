package com.example.xiaovtask.service.auth;

import android.content.Context;
import android.content.Intent;

import com.example.xiaovtask.constant.AppConstants;

import java.net.HttpURLConnection;

/** Applies the current JWT and emits an app-scoped event when the backend rejects it. */
public class AuthHeaderProvider {
    private final Context appContext;
    private final AuthSessionStore sessionStore;

    public AuthHeaderProvider(Context context, AuthSessionStore sessionStore) {
        this.appContext = context.getApplicationContext();
        this.sessionStore = sessionStore;
    }

    public void applyTo(HttpURLConnection connection) {
        String accessToken = sessionStore.getAccessToken();
        if (accessToken != null && !accessToken.trim().isEmpty()) {
            connection.setRequestProperty("Authorization", "Bearer " + accessToken);
        }
    }

    public synchronized void handleResponseCode(int responseCode) {
        if (responseCode != HttpURLConnection.HTTP_UNAUTHORIZED) {
            return;
        }
        String rejectedToken = sessionStore.getAccessToken();
        if (rejectedToken == null) {
            return;
        }
        sessionStore.clear();
        Intent intent = new Intent(AppConstants.ACTION_AUTH_EXPIRED);
        intent.setPackage(appContext.getPackageName());
        appContext.sendBroadcast(intent);
    }
}
