package com.example.xiaovtask.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.ComponentActivity;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.AuthSession;
import com.example.xiaovtask.ui.main.MainActivity;
import com.example.xiaovtask.util.WindowInsetsUtil;

public class AuthActivity extends ComponentActivity {
    private EditText usernameInput;
    private EditText passwordInput;
    private EditText inviteCodeInput;
    private Button loginButton;
    private Button registerButton;
    private ProgressBar progressBar;
    private TextView messageText;
    private AuthViewModel viewModel;
    private String initialMessage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_auth);
        WindowInsetsUtil.applySafeArea(this, findViewById(R.id.authRoot));
        bindViews();
        setupViewModel();
        setupActions();
        if (getIntent().getBooleanExtra(AppConstants.EXTRA_AUTH_EXPIRED, false)) {
            initialMessage = getString(R.string.auth_session_expired);
        }
        viewModel.checkSession();
    }

    private void bindViews() {
        usernameInput = findViewById(R.id.authUsernameInput);
        passwordInput = findViewById(R.id.authPasswordInput);
        inviteCodeInput = findViewById(R.id.authInviteCodeInput);
        loginButton = findViewById(R.id.authLoginButton);
        registerButton = findViewById(R.id.authRegisterButton);
        progressBar = findViewById(R.id.authProgressBar);
        messageText = findViewById(R.id.authMessageText);
    }

    private void setupViewModel() {
        viewModel = new AuthViewModel(
                ServiceLocator.provideAppContext(),
                ServiceLocator.provideAuthRepository()
        );
        viewModel.getAuthResult().observe(this, this::renderAuthResult);
    }

    private void setupActions() {
        loginButton.setOnClickListener(view -> viewModel.login(
                usernameInput.getText().toString(),
                passwordInput.getText().toString()
        ));
        registerButton.setOnClickListener(view -> viewModel.register(
                usernameInput.getText().toString(),
                passwordInput.getText().toString(),
                inviteCodeInput.getText().toString()
        ));
    }

    private void renderAuthResult(AppResult<AuthSession> result) {
        boolean loading = result.getStatus() == AppResult.Status.LOADING;
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        loginButton.setEnabled(!loading);
        registerButton.setEnabled(!loading);
        if (loading) {
            messageText.setVisibility(View.GONE);
            return;
        }
        if (result.getStatus() == AppResult.Status.SUCCESS) {
            openMainPage();
            return;
        }
        String message = result.getMessage();
        if (message == null || message.trim().isEmpty() || "AUTH_REQUIRED".equals(message)) {
            message = initialMessage;
        }
        initialMessage = null;
        if (message == null || message.trim().isEmpty()) {
            messageText.setVisibility(View.GONE);
            return;
        }
        messageText.setText(message);
        messageText.setVisibility(View.VISIBLE);
    }

    private void openMainPage() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
