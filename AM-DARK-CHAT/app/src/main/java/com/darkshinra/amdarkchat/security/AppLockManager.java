package com.darkshinra.amdarkchat.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import androidx.biometric.BiometricManager;

import java.security.SecureRandom;
import java.util.HashSet;
import java.util.Set;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class AppLockManager {
    private static final String PREF_NAME = "amdarkchat_applock";
    private static final String KEY_APP_LOCK_ENABLED = "app_lock_enabled";
    private static final String KEY_BIOMETRIC_ENABLED = "biometric_enabled";
    private static final String KEY_PIN_HASH = "pin_hash";
    private static final String KEY_PIN_SALT = "pin_salt";
    private static final String KEY_LOCKED_CHATS = "locked_chats";

    private static volatile AppLockManager instance;
    private final SharedPreferences prefs;

    private AppLockManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static AppLockManager getInstance(Context context) {
        if (instance == null) {
            synchronized (AppLockManager.class) {
                if (instance == null) {
                    instance = new AppLockManager(context);
                }
            }
        }
        return instance;
    }

    public boolean isAppLockEnabled() {
        return prefs.getBoolean(KEY_APP_LOCK_ENABLED, false);
    }

    public void setAppLockEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_APP_LOCK_ENABLED, enabled).apply();
    }

    public boolean isBiometricEnabled() {
        return prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false);
    }

    public void setBiometricEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply();
    }

    public boolean canUseBiometrics(Context context) {
        BiometricManager bm = BiometricManager.from(context);
        int res = bm.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
        return res == BiometricManager.BIOMETRIC_SUCCESS;
    }

    public void setPin(String pin) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String hash = pbkdf2(pin, salt);
        prefs.edit()
                .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(KEY_PIN_HASH, hash)
                .putBoolean(KEY_APP_LOCK_ENABLED, true)
                .apply();
    }

    public boolean hasPin() {
        return prefs.getString(KEY_PIN_HASH, null) != null;
    }

    public boolean verifyPin(String pin) {
        String saltB64 = prefs.getString(KEY_PIN_SALT, null);
        String storedHash = prefs.getString(KEY_PIN_HASH, null);
        if (saltB64 == null || storedHash == null || pin == null) return false;
        byte[] salt = Base64.decode(saltB64, Base64.NO_WRAP);
        return storedHash.equals(pbkdf2(pin, salt));
    }

    public void toggleChatLocked(String conversationId, boolean locked) {
        Set<String> set = new HashSet<>(prefs.getStringSet(KEY_LOCKED_CHATS, new HashSet<>()));
        if (locked) set.add(conversationId);
        else set.remove(conversationId);
        prefs.edit().putStringSet(KEY_LOCKED_CHATS, set).apply();
    }

    public boolean isChatLocked(String conversationId) {
        Set<String> set = prefs.getStringSet(KEY_LOCKED_CHATS, new HashSet<>());
        return set.contains(conversationId);
    }

    private String pbkdf2(String pin, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, 15000, 256);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] hash = skf.generateSecret(spec).getEncoded();
            return Base64.encodeToString(hash, Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }
}
