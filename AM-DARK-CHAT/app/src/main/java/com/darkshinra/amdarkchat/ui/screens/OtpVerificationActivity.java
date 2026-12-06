package com.darkshinra.amdarkchat.ui.screens;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.darkshinra.amdarkchat.data.remote.SupabaseAuthService;
import com.darkshinra.amdarkchat.security.SecureTokenStore;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.R;
import com.google.android.material.textfield.TextInputEditText;

public class OtpVerificationActivity extends AppCompatActivity {
    private String email;
    private TextInputEditText etCode;
    private TextView tvError;
    private ProgressBar progress;
    private SupabaseAuthService authService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_otp_verification);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_otp));

        authService = new SupabaseAuthService(this);
        email = getIntent().getStringExtra("email");
        if (email == null) email = "";

        TextView tvSub = findViewById(R.id.tv_otp_subtitle);
        tvSub.setText(getString(R.string.subtitle_otp, email));

        etCode = findViewById(R.id.et_otp_code);
        tvError = findViewById(R.id.tv_error);
        progress = findViewById(R.id.progress_otp);

        findViewById(R.id.btn_verify_otp).setOnClickListener(v -> verify());
        findViewById(R.id.btn_resend_otp).setOnClickListener(v -> resend());
    }

    private void verify() {
        String code = etCode.getText() != null ? etCode.getText().toString().trim() : "";
        if (code.length() < 6) {
            tvError.setText("أدخل رمز التحقق المكون من 6 أرقام.");
            tvError.setVisibility(View.VISIBLE);
            return;
        }
        tvError.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
        authService.verifyEmailOtp(email, code, new ResultCallback<SecureTokenStore.StoredAccount>() {
            @Override
            public void onSuccess(SecureTokenStore.StoredAccount data) {
                progress.setVisibility(View.GONE);
                Intent i = new Intent(OtpVerificationActivity.this, MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                finish();
            }

            @Override
            public void onError(String message, int httpCode) {
                progress.setVisibility(View.GONE);
                tvError.setText(message);
                tvError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void resend() {
        progress.setVisibility(View.VISIBLE);
        authService.resendSignupOtp(email, new ResultCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean data) {
                progress.setVisibility(View.GONE);
                Toast.makeText(OtpVerificationActivity.this, "تمت إعادة إرسال الرمز إلى بريدك.", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String message, int httpCode) {
                progress.setVisibility(View.GONE);
                tvError.setText(message);
                tvError.setVisibility(View.VISIBLE);
            }
        });
    }
}
