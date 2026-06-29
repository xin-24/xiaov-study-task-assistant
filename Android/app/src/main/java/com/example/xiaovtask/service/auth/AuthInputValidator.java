package com.example.xiaovtask.service.auth;

import java.util.regex.Pattern;

/** Pure credential-form validation shared by login and registration. */
public final class AuthInputValidator {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{3,32}$");

    public enum Result {
        VALID,
        USERNAME_INVALID,
        PASSWORD_INVALID,
        INVITE_REQUIRED
    }

    private AuthInputValidator() {
    }

    public static Result validate(
            String username,
            String password,
            String inviteCode,
            boolean registering
    ) {
        if (username == null || !USERNAME_PATTERN.matcher(username).matches()) {
            return Result.USERNAME_INVALID;
        }
        if (password == null || password.length() < 8 || password.length() > 128) {
            return Result.PASSWORD_INVALID;
        }
        if (registering && (inviteCode == null || inviteCode.trim().isEmpty())) {
            return Result.INVITE_REQUIRED;
        }
        return Result.VALID;
    }
}
