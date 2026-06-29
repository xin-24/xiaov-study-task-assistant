package com.example.xiaovtask.model;

public class AuthSession {
    private final String accessToken;
    private final String tokenType;
    private final long expiresAt;
    private final long userId;
    private final String username;

    public AuthSession(
            String accessToken,
            String tokenType,
            long expiresAt,
            long userId,
            String username
    ) {
        this.accessToken = accessToken;
        this.tokenType = tokenType;
        this.expiresAt = expiresAt;
        this.userId = userId;
        this.username = username;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public String getTokenType() {
        return tokenType;
    }

    public long getExpiresAt() {
        return expiresAt;
    }

    public long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }
}
