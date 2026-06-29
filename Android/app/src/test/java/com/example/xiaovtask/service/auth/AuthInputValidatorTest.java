package com.example.xiaovtask.service.auth;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class AuthInputValidatorTest {
    @Test
    public void loginAcceptsValidCredentialsWithoutInviteCode() {
        AuthInputValidator.Result result = AuthInputValidator.validate(
                "student_01",
                "password123",
                null,
                false
        );

        assertEquals(AuthInputValidator.Result.VALID, result);
    }

    @Test
    public void registrationRequiresInviteCode() {
        AuthInputValidator.Result result = AuthInputValidator.validate(
                "student_01",
                "password123",
                "",
                true
        );

        assertEquals(AuthInputValidator.Result.INVITE_REQUIRED, result);
    }

    @Test
    public void rejectsUnsafeUsernameAndShortPassword() {
        assertEquals(
                AuthInputValidator.Result.USERNAME_INVALID,
                AuthInputValidator.validate("学生01", "password123", "invite", true)
        );
        assertEquals(
                AuthInputValidator.Result.PASSWORD_INVALID,
                AuthInputValidator.validate("student01", "short", "invite", true)
        );
    }
}
