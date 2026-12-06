package com.darkshinra.amdarkchat.ui.screens;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

import com.darkshinra.amdarkchat.security.AppLockManager;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.R;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;

public class AppLockActivity extends AppCompatActivity {
    private String mode; // setup | unlock | unlock_chat
    private AppLockManager lockManager;
    private TextInputEditText etPin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_lock);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_app_lock));

        lockManager = AppLockManager.getInstance(this);
        mode = getIntent().getStringExtra("mode");
        if (mode == null) mode = "setup";

        SwitchMaterial swLock = findViewById(R.id.sw_enable_lock);
        SwitchMaterial swBio = findViewById(R.id.sw_enable_biometric);
        etPin = findViewById(R.id.et_pin);
        Button btnSave = findViewById(R.id.btn_save_pin);
        Button btnBio = findViewById(R.id.btn_test_biometric);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        if ("unlock".equals(mode) || "unlock_chat".equals(mode)) {
            swLock.setVisibility(View.GONE);
            swBio.setVisibility(View.GONE);
            btnSave.setText("فتح القفل");
            btnBio.setText("استخدام البصمة");
            btnSave.setOnClickListener(v -> verifyAndProceed());
            btnBio.setOnClickListener(v -> promptBiometric(true));
            if (lockManager.isBiometricEnabled() && lockManager.canUseBiometrics(this)) {
                promptBiometric(true);
            }
        } else {
            swLock.setChecked(lockManager.isAppLockEnabled());
            swBio.setChecked(lockManager.isBiometricEnabled());
            swLock.setOnCheckedChangeListener((b, checked) -> lockManager.setAppLockEnabled(checked));
            swBio.setOnCheckedChangeListener((b, checked) -> lockManager.setBiometricEnabled(checked));

            btnSave.setOnClickListener(v -> {
                String pin = etPin.getText() != null ? etPin.getText().toString().trim() : "";
                if (pin.length() < 4) {
                    Toast.makeText(this, "أدخل رمز PIN من 4 إلى 8 أرقام.", Toast.LENGTH_SHORT).show();
                    return;
                }
                lockManager.setPin(pin);
                swLock.setChecked(true);
                Toast.makeText(this, "تم حفظ رمز القفل بأمان (PBKDF2).", Toast.LENGTH_SHORT).show();
            });
            btnBio.setOnClickListener(v -> promptBiometric(false));
        }
    }

    private void verifyAndProceed() {
        String pin = etPin.getText() != null ? etPin.getText().toString().trim() : "";
        if (!lockManager.hasPin() || lockManager.verifyPin(pin)) {
            onUnlocked();
        } else {
            Toast.makeText(this, "رمز PIN غير صحيح.", Toast.LENGTH_SHORT).show();
        }
    }

    private void promptBiometric(boolean proceedOnSuccess) {
        if (!lockManager.canUseBiometrics(this)) {
            Toast.makeText(this, "البصمة أو قفل الجهاز غير مفعّل على هذا الهاتف.", Toast.LENGTH_SHORT).show();
            return;
        }
        BiometricPrompt prompt = new BiometricPrompt(this, ContextCompat.getMainExecutor(this),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                        if (proceedOnSuccess) onUnlocked();
                        else Toast.makeText(AppLockActivity.this, "تم التحقق بالبصمة بنجاح!", Toast.LENGTH_SHORT).show();
                    }
                });
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("AM-DARK-CHAT")
                .setSubtitle("تحقق من هويتك للمتابعة")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK
                        | BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build();
        prompt.authenticate(info);
    }

    private void onUnlocked() {
        if ("unlock_chat".equals(mode)) {
            Intent i = new Intent(this, ChatActivity.class);
            i.putExtra("conversation_id", getIntent().getStringExtra("conversation_id"));
            i.putExtra("chat_title", getIntent().getStringExtra("chat_title"));
            i.putExtra("chat_type", getIntent().getStringExtra("chat_type"));
            i.putExtra("other_user_id", getIntent().getStringExtra("other_user_id"));
            startActivity(i);
        } else {
            startActivity(new Intent(this, MainActivity.class));
        }
        finish();
    }
}
