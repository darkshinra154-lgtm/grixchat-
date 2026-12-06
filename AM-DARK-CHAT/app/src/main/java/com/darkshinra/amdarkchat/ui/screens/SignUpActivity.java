package com.darkshinra.amdarkchat.ui.screens;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.darkshinra.amdarkchat.data.remote.SupabaseAuthService;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.utils.ValidationUtils;
import com.darkshinra.amdarkchat.R;
import com.google.android.material.textfield.TextInputEditText;

public class SignUpActivity extends AppCompatActivity {
    private TextInputEditText etFullName, etUsername, etEmail, etPhone, etPassword, etConfirm;
    private TextView tvError;
    private ProgressBar progress;
    private SupabaseAuthService authService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sign_up);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_sign_up));

        authService = new SupabaseAuthService(this);
        etFullName = findViewById(R.id.et_full_name);
        etUsername = findViewById(R.id.et_username);
        etEmail = findViewById(R.id.et_email);
        etPhone = findViewById(R.id.et_phone);
        etPassword = findViewById(R.id.et_password);
        etConfirm = findViewById(R.id.et_confirm_password);
        tvError = findViewById(R.id.tv_error);
        progress = findViewById(R.id.progress_signup);

        findViewById(R.id.btn_create_account).setOnClickListener(v -> performSignUp());
        findViewById(R.id.tv_go_sign_in).setOnClickListener(v -> finish());
    }

    private void performSignUp() {
        String fullName = textOf(etFullName);
        String username = textOf(etUsername).toLowerCase();
        String email = textOf(etEmail);
        String phone = textOf(etPhone);
        String password = etPassword.getText() != null ? etPassword.getText().toString() : "";
        String confirm = etConfirm.getText() != null ? etConfirm.getText().toString() : "";

        if (fullName.length() < 2) {
            showError("يرجى إدخال الاسم الكامل.");
            return;
        }
        if (!ValidationUtils.isValidUsername(username)) {
            showError(getString(R.string.err_invalid_username));
            return;
        }
        if (!ValidationUtils.isValidEmail(email)) {
            showError(getString(R.string.err_invalid_email));
            return;
        }
        if (!ValidationUtils.isValidOptionalPhone(phone)) {
            showError("رقم الهاتف الاختياري يجب أن يكون بالصيغة الدولية مثل +201000000000.");
            return;
        }
        if (!ValidationUtils.isStrongPassword(password)) {
            showError(getString(R.string.err_short_password));
            return;
        }
        if (!password.equals(confirm)) {
            showError(getString(R.string.err_password_mismatch));
            return;
        }

        tvError.setVisibility(View.GONE);
        setLoading(true);

        authService.signUp(email, password, fullName, username, phone, new ResultCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean otpRequired) {
                setLoading(false);
                if (otpRequired) {
                    Intent i = new Intent(SignUpActivity.this, OtpVerificationActivity.class);
                    i.putExtra("email", email);
                    startActivity(i);
                } else {
                    Intent i = new Intent(SignUpActivity.this, MainActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(i);
                }
                finish();
            }

            @Override
            public void onError(String message, int httpCode) {
                setLoading(false);
                showError(message);
            }
        });
    }

    private String textOf(TextInputEditText et) {
        return et.getText() != null ? et.getText().toString().trim() : "";
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        findViewById(R.id.btn_create_account).setEnabled(!loading);
    }

    private void showError(String msg) {
        tvError.setText(msg);
        tvError.setVisibility(View.VISIBLE);
    }
}
