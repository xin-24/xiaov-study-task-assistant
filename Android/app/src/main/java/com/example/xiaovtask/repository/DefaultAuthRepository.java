package com.example.xiaovtask.repository;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.AuthSession;
import com.example.xiaovtask.service.auth.AuthService;
import com.example.xiaovtask.service.auth.AuthSessionStore;
import com.example.xiaovtask.util.AppExecutors;

public class DefaultAuthRepository implements AuthRepository {
    private final AuthService authService;
    private final AuthSessionStore sessionStore;
    private final AppExecutors appExecutors;

    public DefaultAuthRepository(
            AuthService authService,
            AuthSessionStore sessionStore,
            AppExecutors appExecutors
    ) {
        this.authService = authService;
        this.sessionStore = sessionStore;
        this.appExecutors = appExecutors;
    }

    @Override
    public void register(
            String username,
            String password,
            String inviteCode,
            AppCallback<AuthSession> callback
    ) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.networkIO(() -> authService.register(
                username,
                password,
                inviteCode,
                result -> persistSession(result, callback)
        ));
    }

    @Override
    public void login(String username, String password, AppCallback<AuthSession> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.networkIO(() -> authService.login(
                username,
                password,
                result -> persistSession(result, callback)
        ));
    }

    @Override
    public void getActiveSession(AppCallback<AuthSession> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> {
            AuthSession session = sessionStore.getActiveSession();
            if (session == null) {
                appExecutors.mainThread(() -> callback.onResult(AppResult.empty("AUTH_REQUIRED")));
                return;
            }
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(session)));
        });
    }

    @Override
    public void clearSession(AppCallback<Boolean> callback) {
        appExecutors.diskIO(() -> {
            sessionStore.clear();
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(true)));
        });
    }

    private void persistSession(AppResult<AuthSession> result, AppCallback<AuthSession> callback) {
        if (result.getStatus() != AppResult.Status.SUCCESS || result.getData() == null) {
            appExecutors.mainThread(() -> callback.onResult(result));
            return;
        }
        AuthSession session = result.getData();
        appExecutors.diskIO(() -> {
            sessionStore.save(session);
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(session)));
        });
    }
}
