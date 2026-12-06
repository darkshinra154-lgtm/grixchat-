package com.darkshinra.amdarkchat.ui.screens;

import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.darkshinra.amdarkchat.data.local.AppConfigStore;
import com.darkshinra.amdarkchat.data.remote.SupabaseClient;
import com.darkshinra.amdarkchat.utils.AppExecutors;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.R;
import com.google.android.material.textfield.TextInputEditText;

public class SupabaseConfigActivity extends AppCompatActivity {
    private TextInputEditText etUrl, etAnon, etLivekit;
    private CheckBox cbGoogle, cbGithub, cbApple, cbX, cbFacebook;
    private TextView tvStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_supabase_config);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_supabase_config));

        etUrl = findViewById(R.id.et_supabase_url);
        etAnon = findViewById(R.id.et_supabase_anon);
        etLivekit = findViewById(R.id.et_livekit_url);
        cbGoogle = findViewById(R.id.cb_oauth_google);
        cbGithub = findViewById(R.id.cb_oauth_github);
        cbApple = findViewById(R.id.cb_oauth_apple);
        cbX = findViewById(R.id.cb_oauth_x);
        cbFacebook = findViewById(R.id.cb_oauth_facebook);
        tvStatus = findViewById(R.id.tv_test_status);

        AppConfigStore cfg = AppConfigStore.getInstance(this);
        etUrl.setText(cfg.getSupabaseUrl());
        etAnon.setText(cfg.getSupabaseAnonKey());
        etLivekit.setText(cfg.getLivekitUrl());
        cbGoogle.setChecked(cfg.isOAuthProviderEnabled("google"));
        cbGithub.setChecked(cfg.isOAuthProviderEnabled("github"));
        cbApple.setChecked(cfg.isOAuthProviderEnabled("apple"));
        cbX.setChecked(cfg.isOAuthProviderEnabled("twitter"));
        cbFacebook.setChecked(cfg.isOAuthProviderEnabled("facebook"));

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_save_config).setOnClickListener(v -> save(false));
        findViewById(R.id.btn_test_connection).setOnClickListener(v -> save(true));
    }

    private void save(boolean runTest) {
        String url = etUrl.getText() != null ? etUrl.getText().toString().trim() : "";
        String anon = etAnon.getText() != null ? etAnon.getText().toString().trim() : "";
        String livekit = etLivekit.getText() != null ? etLivekit.getText().toString().trim() : "";

        if (!url.startsWith("https://") || anon.length() < 20) {
            tvStatus.setVisibility(View.VISIBLE);
            tvStatus.setText("تحقق من صيغة الرابط (https://...) والمفتاح العام (Anon Key).");
            return;
        }
        if (anon.contains("service_role")) {
            tvStatus.setVisibility(View.VISIBLE);
            tvStatus.setText("تحذير أمني: لا تضع مفتاح service_role داخل التطبيق!");
            return;
        }

        AppConfigStore cfg = AppConfigStore.getInstance(this);
        cfg.saveSupabaseConfig(url, anon, livekit);
        cfg.setOAuthProviderEnabled("google", cbGoogle.isChecked());
        cfg.setOAuthProviderEnabled("github", cbGithub.isChecked());
        cfg.setOAuthProviderEnabled("apple", cbApple.isChecked());
        cfg.setOAuthProviderEnabled("twitter", cbX.isChecked());
        cfg.setOAuthProviderEnabled("facebook", cbFacebook.isChecked());

        if (!runTest) {
            Toast.makeText(this, "تم حفظ إعدادات الاتصال", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvStatus.setVisibility(View.VISIBLE);
        tvStatus.setText("جارٍ اختبار الاتصال بـ Supabase...");
        AppExecutors.getInstance().networkIO().execute(() -> {
            boolean ok = SupabaseClient.getInstance(this).testHealthCheck();
            AppExecutors.getInstance().postMain(() ->
                    tvStatus.setText(ok
                            ? "تم الاتصال بنجاح بخدمة Supabase Auth!"
                            : "تعذر الوصول إلى نقطة الفحص. تأكد من الرابط والمفتاح والإنترنت."));
        });
    }
}
