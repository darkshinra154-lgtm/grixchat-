package com.darkshinra.amdarkchat.ui.screens;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.browser.customtabs.CustomTabsIntent;

import com.darkshinra.amdarkchat.data.local.AppConfigStore;
import com.darkshinra.amdarkchat.data.remote.SupabaseAuthService;
import com.darkshinra.amdarkchat.security.SecureTokenStore;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.utils.ValidationUtils;
import com.darkshinra.amdarkchat.R;
import com.google.android.material.textfield.TextInputEditText;

public class SignInActivity extends AppCompatActivity {
    private TextInputEditText etEmail, etPassword;
    private CheckBox cbRemember;
    private TextView tvError;
    private ProgressBar progress;
    private View bannerMissing;
    private SupabaseAuthService authService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sign_in);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_sign_in));

        authService = new SupabaseAuthService(this);
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        cbRemember = findViewById(R.id.cb_remember);
        tvError = findViewById(R.id.tv_error);
        progress = findViewById(R.id.progress_login);
        bannerMissing = findViewById(R.id.banner_supabase_missing);

        findViewById(R.id.btn_open_supabase_setup).setOnClickListener(v ->
                startActivity(new Intent(this, SupabaseConfigActivity.class)));
        findViewById(R.id.btn_config_footer).setOnClickListener(v ->
                startActivity(new Intent(this, SupabaseConfigActivity.class)));
        findViewById(R.id.btn_sign_in).setOnClickListener(v -> performLogin());
        findViewById(R.id.tv_forgot_password).setOnClickListener(v ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)));
        findViewById(R.id.tv_go_sign_up).setOnClickListener(v ->
                startActivity(new Intent(this, SignUpActivity.class)));

        bindOAuthButton(R.id.btn_oauth_google, "google", "Google");
        bindOAuthButton(R.id.btn_oauth_github, "github", "GitHub");
        bindOAuthButton(R.id.btn_oauth_apple, "apple", "Apple");
        bindOAuthButton(R.id.btn_oauth_x, "twitter", "X (Twitter)");
        bindOAuthButton(R.id.btn_oauth_facebook, "facebook", "Facebook");

        handleOAuthCallback(getIntent());
    }

    @Override
    protected void onResume() {
        super.onResume();
        bannerMissing.setVisibility(AppConfigStore.getInstance(this).isConfigured() ? View.GONE : View.VISIBLE);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleOAuthCallback(intent);
    }

    private void bindOAuthButton(int viewId, String providerKey, String displayName) {
        findViewById(viewId).setOnClickListener(v -> {
            AppConfigStore cfg = AppConfigStore.getInstance(this);
            if (!cfg.isConfigured()) {
                startActivity(new Intent(this, SupabaseConfigActivity.class));
                return;
            }
            if (!cfg.isOAuthProviderEnabled(providerKey)) {
                new AlertDialog.Builder(this)
                        .setTitle("مزود " + displayName + " غير مفعّل")
                        .setMessage(getString(R.string.oauth_not_configured, displayName))
                        .setPositiveButton("فتح إعدادات Supabase", (d, w) ->
                                startActivity(new Intent(this, SupabaseConfigActivity.class)))
                        .setNegativeButton("إغلاق", null)
                        .show();
                return;
            }
            String authUrl = authService.buildPkceAuthorizeUrl(providerKey);
            CustomTabsIntent customTabs = new CustomTabsIntent.Builder().build();
            customTabs.launchUrl(this, Uri.parse(authUrl));
        });
    }

    private void handleOAuthCallback(Intent intent) {
        if (intent == null || intent.getData() == null) return;
        Uri data = intent.getData();
        if ("amdarkchat".equals(data.getScheme()) && "auth-callback".equals(data.getHost())) {
            String code = data.getQueryParameter("code");
            if (code != null && !code.isEmpty()) {
                setLoading(true);
                authService.exchangePkceCode(code, new ResultCallback<SecureTokenStore.StoredAccount>() {
                    @Override
                    public void onSuccess(SecureTokenStore.StoredAccount acc) {
                        setLoading(false);
                        goMain();
                    }

                    @Override
                    public void onError(String message, int httpCode) {
                        setLoading(false);
                        showError(message);
                    }
                });
            }
        }
    }

    private void performLogin() {
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        String pass = etPassword.getText() != null ? etPassword.getText().toString() : "";

        if (!ValidationUtils.isValidEmail(email)) {
            showError(getString(R.string.err_invalid_email));
            return;
        }
        if (pass.isEmpty()) {
            showError("يرجى إدخال كلمة المرور.");
            return;
        }

        tvError.setVisibility(View.GONE);
        setLoading(true);
        authService.signInWithPassword(email, pass, cbRemember.isChecked(), new ResultCallback<SecureTokenStore.StoredAccount>() {
            @Override
            public void onSuccess(SecureTokenStore.StoredAccount data) {
                setLoading(false);
                goMain();
            }

            @Override
            public void onError(String message, int httpCode) {
                setLoading(false);
                showError(message);
            }
        });
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        findViewById(R.id.btn_sign_in).setEnabled(!loading);
    }

    private void showError(String msg) {
        tvError.setText(msg);
        tvError.setVisibility(View.VISIBLE);
    }

    private void goMain() {
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }
}
