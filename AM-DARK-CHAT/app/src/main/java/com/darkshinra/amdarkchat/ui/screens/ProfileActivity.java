package com.darkshinra.amdarkchat.ui.screens;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.darkshinra.amdarkchat.data.models.UserProfile;
import com.darkshinra.amdarkchat.data.remote.SupabaseRestService;
import com.darkshinra.amdarkchat.security.SecureTokenStore;
import com.darkshinra.amdarkchat.utils.AppExecutors;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.utils.ValidationUtils;
import com.darkshinra.amdarkchat.R;
import com.google.android.material.textfield.TextInputEditText;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public class ProfileActivity extends AppCompatActivity {
    private TextInputEditText etFullName, etUsername, etBio, etPhone;
    private SupabaseRestService rest;
    private String userId;
    private String avatarPath = "";

    private final ActivityResultLauncher<PickVisualMediaRequest> avatarPicker =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri == null) return;
                AppExecutors.getInstance().networkIO().execute(() -> {
                    try (InputStream is = getContentResolver().openInputStream(uri)) {
                        if (is == null) return;
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        byte[] buf = new byte[4096];
                        int r;
                        while ((r = is.read(buf)) != -1) bos.write(buf, 0, r);
                        String path = userId + "/avatar_" + System.currentTimeMillis() + ".jpg";
                        rest.uploadBytesToStorage("avatars", path, bos.toByteArray(), "image/jpeg");
                        avatarPath = path;
                        runOnUiThread(() -> Toast.makeText(this, "تم رفع الصورة الشخصية — اضغط حفظ التعديلات", Toast.LENGTH_SHORT).show());
                    } catch (Exception e) {
                        runOnUiThread(() -> Toast.makeText(this, "فشل رفع الصورة", Toast.LENGTH_SHORT).show());
                    }
                });
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_profile));

        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(this).getActiveAccount();
        if (acc == null) { finish(); return; }
        userId = acc.userId;
        rest = new SupabaseRestService(this);

        etFullName = findViewById(R.id.et_full_name);
        etUsername = findViewById(R.id.et_username);
        etBio = findViewById(R.id.et_bio);
        etPhone = findViewById(R.id.et_phone);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_change_avatar).setOnClickListener(v ->
                avatarPicker.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));
        findViewById(R.id.btn_save_profile).setOnClickListener(v -> saveProfile());
        findViewById(R.id.btn_share_profile_link).setOnClickListener(v -> {
            String uname = etUsername.getText() != null ? etUsername.getText().toString().trim() : "";
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, "تواصل معي على AM-DARK-CHAT عبر اسم المستخدم: @" + uname);
            startActivity(Intent.createChooser(send, "مشاركة الحساب"));
        });

        loadProfile();
    }

    private void loadProfile() {
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                UserProfile p = rest.fetchMyProfile(userId);
                if (p != null) {
                    runOnUiThread(() -> {
                        etFullName.setText(p.fullName);
                        etUsername.setText(p.username);
                        etBio.setText(p.bio);
                        etPhone.setText(p.phoneE164);
                        avatarPath = p.avatarPath;
                    });
                }
            } catch (Exception ignored) {}
        });
    }

    private void saveProfile() {
        String name = etFullName.getText() != null ? etFullName.getText().toString().trim() : "";
        String user = etUsername.getText() != null ? etUsername.getText().toString().trim().toLowerCase() : "";
        String bio = etBio.getText() != null ? etBio.getText().toString().trim() : "";
        String phone = etPhone.getText() != null ? etPhone.getText().toString().trim() : "";

        if (!ValidationUtils.isValidUsername(user)) {
            Toast.makeText(this, R.string.err_invalid_username, Toast.LENGTH_SHORT).show();
            return;
        }
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                rest.updateMyProfile(userId, name, user, bio, phone, avatarPath);
                runOnUiThread(() -> Toast.makeText(this, "تم حفظ الملف الشخصي", Toast.LENGTH_SHORT).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
    }
}
