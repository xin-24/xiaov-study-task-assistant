package com.example.xiaovtask.repository;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.AuthSession;

public interface AuthRepository {
    void register(String username, String password, String inviteCode, AppCallback<AuthSession> callback);

    void login(String username, String password, AppCallback<AuthSession> callback);

    void getActiveSession(AppCallback<AuthSession> callback);

    void clearSession(AppCallback<Boolean> callback);
}
