package com.darkshinra.amdarkchat.ui.screens;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

import com.darkshinra.amdarkchat.data.local.AppConfigStore;
import com.darkshinra.amdarkchat.data.local.LocalCacheDbHelper;
import com.darkshinra.amdarkchat.data.models.PrivacySettings;
import com.darkshinra.amdarkchat.data.remote.SupabaseAuthService;
import com.darkshinra.amdarkchat.data.remote.SupabaseRestService;
import com.darkshinra.amdarkchat.security.SecureTokenStore;
import com.darkshinra.amdarkchat.utils.AppExecutors;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.R;
import com.google.android.material.switchmaterial.SwitchMaterial;

public class SettingsActivity extends AppCompatActivity {
    private PrivacySettings privacy = new PrivacySettings();
    private String userId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_settings));

        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(this).getActiveAccount();
        userId = acc != null ? acc.userId : "";

        AppConfigStore cfg = AppConfigStore.getInstance(this);
        SwitchMaterial swDark = findViewById(R.id.sw_dark_mode);
        SwitchMaterial swReceipts = findViewById(R.id.sw_read_receipts);
        SwitchMaterial swMuteUnknown = findViewById(R.id.sw_mute_unknown);
        SwitchMaterial swHd = findViewById(R.id.sw_hd_media);

        swDark.setChecked(cfg.isDarkMode());
        swHd.setChecked(cfg.isHdMediaDefault());

        swDark.setOnCheckedChangeListener((b, checked) -> {
            cfg.setDarkMode(checked);
            AppCompatDelegate.setDefaultNightMode(
                    checked ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        });
        swHd.setOnCheckedChangeListener((b, checked) -> cfg.setHdMediaDefault(checked));

        if (!userId.isEmpty()) {
            AppExecutors.getInstance().networkIO().execute(() -> {
                try {
                    privacy = new SupabaseRestService(this).fetchPrivacySettings(userId);
                    runOnUiThread(() -> {
                        swReceipts.setChecked(privacy.readReceiptsEnabled);
                        swMuteUnknown.setChecked(privacy.muteUnknownCallers);
                        swReceipts.setOnCheckedChangeListener((b, c) -> {
                            privacy.readReceiptsEnabled = c;
                            savePrivacy();
                        });
                        swMuteUnknown.setOnCheckedChangeListener((b, c) -> {
                            privacy.muteUnknownCallers = c;
                            savePrivacy();
                        });
                    });
                } catch (Exception ignored) {}
            });
        }

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_open_applock).setOnClickListener(v ->
                startActivity(new Intent(this, AppLockActivity.class)));
        findViewById(R.id.btn_open_devices).setOnClickListener(v ->
                startActivity(new Intent(this, DevicesSessionsActivity.class)));
        findViewById(R.id.btn_open_storage).setOnClickListener(v ->
                startActivity(new Intent(this, StorageManagerActivity.class)));
        findViewById(R.id.btn_open_supabase).setOnClickListener(v ->
                startActivity(new Intent(this, SupabaseConfigActivity.class)));

        findViewById(R.id.btn_logout).setOnClickListener(v ->
                new SupabaseAuthService(this).signOut(false, new ResultCallback<Boolean>() {
                    @Override public void onSuccess(Boolean data) {
                        LocalCacheDbHelper.getInstance(SettingsActivity.this).clearAllForLogout();
                        Intent i = new Intent(SettingsActivity.this, SignInActivity.class);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(i);
                        finish();
                    }
                    @Override public void onError(String message, int httpCode) {}
                }));

        findViewById(R.id.btn_logout_others).setOnClickListener(v ->
                new SupabaseAuthService(this).signOut(true, new ResultCallback<Boolean>() {
                    @Override public void onSuccess(Boolean data) {
                        Toast.makeText(SettingsActivity.this, "تم إنهاء الجلسات الأخرى.", Toast.LENGTH_SHORT).show();
                    }
                    @Override public void onError(String message, int httpCode) {
                        Toast.makeText(SettingsActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                }));
    }

    private void savePrivacy() {
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                new SupabaseRestService(this).updatePrivacySettings(userId, privacy);
            } catch (Exception ignored) {}
        });
    }
}
