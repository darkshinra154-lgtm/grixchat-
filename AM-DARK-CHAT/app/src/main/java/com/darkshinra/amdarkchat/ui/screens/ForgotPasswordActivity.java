package com.darkshinra.amdarkchat.ui.screens;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.darkshinra.amdarkchat.data.remote.SupabaseAuthService;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.utils.ValidationUtils;
import com.darkshinra.amdarkchat.R;
import com.google.android.material.textfield.TextInputEditText;

public class ForgotPasswordActivity extends AppCompatActivity {
    private TextInputEditText etEmail;
    private TextView tvStatus;
    private SupabaseAuthService authService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_forgot));

        authService = new SupabaseAuthService(this);
        etEmail = findViewById(R.id.et_email);
        tvStatus = findViewById(R.id.tv_status);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_send_reset).setOnClickListener(v -> sendReset());
    }

    private void sendReset() {
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        if (!ValidationUtils.isValidEmail(email)) {
            tvStatus.setVisibility(View.VISIBLE);
            tvStatus.setTextColor(getColor(R.color.status_danger));
            tvStatus.setText(R.string.err_invalid_email);
            return;
        }
        authService.sendPasswordReset(email, new ResultCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean data) {
                tvStatus.setVisibility(View.VISIBLE);
                tvStatus.setTextColor(getColor(R.color.accent_primary));
                tvStatus.setText("تم إرسال رابط إعادة تعيين كلمة المرور إلى بريدك الإلكتروني.");
            }

            @Override
            public void onError(String message, int httpCode) {
                tvStatus.setVisibility(View.VISIBLE);
                tvStatus.setTextColor(getColor(R.color.status_danger));
                tvStatus.setText(message);
            }
        });
    }
}
