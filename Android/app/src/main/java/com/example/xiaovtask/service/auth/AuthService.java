package com.example.xiaovtask.service.auth;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.AuthSession;

public interface AuthService {
    void register(String username, String password, String inviteCode, AppCallback<AuthSession> callback);

    void login(String username, String password, AppCallback<AuthSession> callback);
}
