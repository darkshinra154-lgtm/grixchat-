package com.darkshinra.amdarkchat.ui.screens;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

import com.darkshinra.amdarkchat.security.AppLockManager;
import com.darkshinra.amdarkchat.security.SecureTokenStore;
import com.darkshinra.amdarkchat.R;

public class SplashActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        new Handler(Looper.getMainLooper()).postDelayed(this::routeNext, 500);
    }

    private void routeNext() {
        SecureTokenStore store = SecureTokenStore.getInstance(this);
        SecureTokenStore.StoredAccount acc = store.getActiveAccount();
        if (acc != null && store.isRememberEnabled()) {
            if (AppLockManager.getInstance(this).isAppLockEnabled()) {
                Intent lockIntent = new Intent(this, AppLockActivity.class);
                lockIntent.putExtra("mode", "unlock");
                startActivity(lockIntent);
            } else {
                startActivity(new Intent(this, MainActivity.class));
            }
        } else {
            startActivity(new Intent(this, SignInActivity.class));
        }
        finish();
    }
}
