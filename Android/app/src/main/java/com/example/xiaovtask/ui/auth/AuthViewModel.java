package com.example.xiaovtask.ui.auth;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.AuthSession;
import com.example.xiaovtask.repository.AuthRepository;
import com.example.xiaovtask.service.auth.AuthInputValidator;

import java.util.Locale;

public class AuthViewModel {
    private final Context appContext;
    private final AuthRepository authRepository;
    private final MutableLiveData<AppResult<AuthSession>> authResult = new MutableLiveData<>();

    public AuthViewModel(Context context, AuthRepository authRepository) {
        this.appContext = context.getApplicationContext();
        this.authRepository = authRepository;
    }

    public LiveData<AppResult<AuthSession>> getAuthResult() {
        return authResult;
    }

    public void checkSession() {
        authRepository.getActiveSession(authResult::setValue);
    }

    public void login(String username, String password) {
        String normalizedUsername = normalizeUsername(username);
        String validationMessage = getValidationMessage(AuthInputValidator.validate(
                normalizedUsername,
                password,
                null,
                false
        ));
        if (validationMessage != null) {
            authResult.setValue(AppResult.empty(validationMessage));
            return;
        }
        authRepository.login(normalizedUsername, password, authResult::setValue);
    }

    public void register(String username, String password, String inviteCode) {
        String normalizedUsername = normalizeUsername(username);
        String validationMessage = getValidationMessage(AuthInputValidator.validate(
                normalizedUsername,
                password,
                inviteCode,
                true
        ));
        if (validationMessage != null) {
            authResult.setValue(AppResult.empty(validationMessage));
            return;
        }
        authRepository.register(
                normalizedUsername,
                password,
                inviteCode.trim(),
                authResult::setValue
        );
    }

    private String getValidationMessage(AuthInputValidator.Result validationResult) {
        switch (validationResult) {
            case USERNAME_INVALID:
                return appContext.getString(R.string.auth_username_invalid);
            case PASSWORD_INVALID:
                return appContext.getString(R.string.auth_password_invalid);
            case INVITE_REQUIRED:
                return appContext.getString(R.string.auth_invite_required);
            default:
                return null;
        }
    }

    private String normalizeUsername(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.US);
    }
}
