package com.darkshinra.amdarkchat.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Encrypts active session tokens and multi-account sessions using Android KeyStore AES-256-GCM.
 */
public final class SecureTokenStore {
    private static final String KEY_ALIAS = "amdarkchat_session_aes";
    private static final String PREF_NAME = "amdarkchat_secure_tokens";
    private static final String KEY_ACTIVE_UID = "active_uid";
    private static final String KEY_ACCOUNTS = "accounts_blob";
    private static final String KEY_REMEMBER = "remember_session";
    private static final String KEY_PKCE_VERIFIER = "pkce_verifier";

    private static volatile SecureTokenStore instance;
    private final SharedPreferences prefs;

    public static final class StoredAccount {
        public String userId;
        public String email;
        public String username;
        public String fullName;
        public String accessToken;
        public String refreshToken;
        public long expiresAtEpochSec;
    }

    private SecureTokenStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        ensureKeyExists();
    }

    public static SecureTokenStore getInstance(Context context) {
        if (instance == null) {
            synchronized (SecureTokenStore.class) {
                if (instance == null) {
                    instance = new SecureTokenStore(context);
                }
            }
        }
        return instance;
    }

    private void ensureKeyExists() {
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            if (!ks.containsAlias(KEY_ALIAS)) {
                KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
                kg.init(new KeyGenParameterSpec.Builder(
                        KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build());
                kg.generateKey();
            }
        } catch (Exception ignored) {}
    }

    private String encrypt(String plain) {
        if (plain == null) return "";
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            SecretKey key = (SecretKey) ks.getKey(KEY_ALIAS, null);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] iv = cipher.getIV();
            byte[] enc = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            return Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(enc, Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }

    private String decrypt(String blob) {
        if (blob == null || !blob.contains(":")) return "";
        try {
            String[] parts = blob.split(":", 2);
            byte[] iv = Base64.decode(parts[0], Base64.NO_WRAP);
            byte[] enc = Base64.decode(parts[1], Base64.NO_WRAP);
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            SecretKey key = (SecretKey) ks.getKey(KEY_ALIAS, null);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
            byte[] dec = cipher.doFinal(enc);
            return new String(dec, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    public synchronized void saveSession(StoredAccount account, boolean remember) {
        prefs.edit().putBoolean(KEY_REMEMBER, remember).apply();
        List<StoredAccount> list = loadAllAccounts();
        boolean updated = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).userId.equals(account.userId)) {
                list.set(i, account);
                updated = true;
                break;
            }
        }
        if (!updated) list.add(account);
        saveAccountsList(list);
        prefs.edit().putString(KEY_ACTIVE_UID, account.userId).apply();
    }

    public synchronized StoredAccount getActiveAccount() {
        String activeId = prefs.getString(KEY_ACTIVE_UID, null);
        if (activeId == null) return null;
        for (StoredAccount acc : loadAllAccounts()) {
            if (activeId.equals(acc.userId)) return acc;
        }
        return null;
    }

    public synchronized List<StoredAccount> loadAllAccounts() {
        List<StoredAccount> out = new ArrayList<>();
        String enc = prefs.getString(KEY_ACCOUNTS, "");
        if (enc.isEmpty()) return out;
        String json = decrypt(enc);
        if (json.isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                StoredAccount a = new StoredAccount();
                a.userId = o.optString("userId");
                a.email = o.optString("email");
                a.username = o.optString("username");
                a.fullName = o.optString("fullName");
                a.accessToken = o.optString("accessToken");
                a.refreshToken = o.optString("refreshToken");
                a.expiresAtEpochSec = o.optLong("expiresAt");
                out.add(a);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private void saveAccountsList(List<StoredAccount> list) {
        try {
            JSONArray arr = new JSONArray();
            for (StoredAccount a : list) {
                JSONObject o = new JSONObject();
                o.put("userId", a.userId);
                o.put("email", a.email);
                o.put("username", a.username);
                o.put("fullName", a.fullName);
                o.put("accessToken", a.accessToken);
                o.put("refreshToken", a.refreshToken);
                o.put("expiresAt", a.expiresAtEpochSec);
                arr.put(o);
            }
            prefs.edit().putString(KEY_ACCOUNTS, encrypt(arr.toString())).apply();
        } catch (Exception ignored) {}
    }

    public synchronized void switchActiveAccount(String userId) {
        prefs.edit().putString(KEY_ACTIVE_UID, userId).apply();
    }

    public synchronized void removeActiveAccount() {
        String activeId = prefs.getString(KEY_ACTIVE_UID, null);
        if (activeId == null) return;
        List<StoredAccount> list = loadAllAccounts();
        List<StoredAccount> remaining = new ArrayList<>();
        for (StoredAccount a : list) {
            if (!activeId.equals(a.userId)) remaining.add(a);
        }
        saveAccountsList(remaining);
        String nextUid = remaining.isEmpty() ? null : remaining.get(0).userId;
        prefs.edit().putString(KEY_ACTIVE_UID, nextUid).apply();
    }

    public synchronized void clearAll() {
        prefs.edit().clear().apply();
    }

    public boolean isRememberEnabled() {
        return prefs.getBoolean(KEY_REMEMBER, true);
    }

    public void savePkceVerifier(String verifier) {
        prefs.edit().putString(KEY_PKCE_VERIFIER, verifier).apply();
    }

    public String consumePkceVerifier() {
        String v = prefs.getString(KEY_PKCE_VERIFIER, null);
        prefs.edit().remove(KEY_PKCE_VERIFIER).apply();
        return v;
    }
}
