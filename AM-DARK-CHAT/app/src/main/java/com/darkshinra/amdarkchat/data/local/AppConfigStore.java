package com.darkshinra.amdarkchat.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import com.darkshinra.amdarkchat.BuildConfig;

public final class AppConfigStore {
    private static final String PREF_NAME = "amdarkchat_config";
    private static final String KEY_SUPABASE_URL = "supabase_url";
    private static final String KEY_SUPABASE_ANON = "supabase_anon_key";
    private static final String KEY_LIVEKIT_URL = "livekit_url";
    private static final String KEY_OAUTH_GOOGLE = "oauth_google_enabled";
    private static final String KEY_OAUTH_GITHUB = "oauth_github_enabled";
    private static final String KEY_OAUTH_APPLE = "oauth_apple_enabled";
    private static final String KEY_OAUTH_X = "oauth_x_enabled";
    private static final String KEY_OAUTH_FACEBOOK = "oauth_facebook_enabled";
    private static final String KEY_DARK_MODE = "dark_mode";
    private static final String KEY_FONT_SCALE = "font_scale";
    private static final String KEY_HD_MEDIA = "hd_media_default";
    private static final String KEY_LANGUAGE = "app_language";

    private static volatile AppConfigStore instance;
    private final SharedPreferences prefs;

    private AppConfigStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static AppConfigStore getInstance(Context context) {
        if (instance == null) {
            synchronized (AppConfigStore.class) {
                if (instance == null) {
                    instance = new AppConfigStore(context);
                }
            }
        }
        return instance;
    }

    public String getSupabaseUrl() {
        String saved = prefs.getString(KEY_SUPABASE_URL, "");
        if (!saved.isEmpty()) return normalizeUrl(saved);
        String bc = BuildConfig.SUPABASE_URL;
        if (bc == null || "unset".equals(bc)) return "";
        return normalizeUrl(bc);
    }

    public String getSupabaseAnonKey() {
        String saved = prefs.getString(KEY_SUPABASE_ANON, "");
        if (!saved.isEmpty()) return saved.trim();
        String bc = BuildConfig.SUPABASE_ANON_KEY;
        if (bc == null || "unset".equals(bc)) return "";
        return bc.trim();
    }

    public String getLivekitUrl() {
        String saved = prefs.getString(KEY_LIVEKIT_URL, "");
        if (!saved.isEmpty()) return saved.trim();
        String bc = BuildConfig.LIVEKIT_URL;
        if (bc == null || "unset".equals(bc)) return "";
        return bc.trim();
    }

    public void saveSupabaseConfig(String url, String anonKey, String livekitUrl) {
        prefs.edit()
                .putString(KEY_SUPABASE_URL, normalizeUrl(url))
                .putString(KEY_SUPABASE_ANON, anonKey == null ? "" : anonKey.trim())
                .putString(KEY_LIVEKIT_URL, livekitUrl == null ? "" : livekitUrl.trim())
                .apply();
    }

    public boolean isConfigured() {
        String url = getSupabaseUrl();
        String key = getSupabaseAnonKey();
        return url.startsWith("https://") && !url.contains("YOUR_PROJECT") && key.length() > 20;
    }

    public void setOAuthProviderEnabled(String provider, boolean enabled) {
        String key = keyForProvider(provider);
        if (key != null) prefs.edit().putBoolean(key, enabled).apply();
    }

    public boolean isOAuthProviderEnabled(String provider) {
        String key = keyForProvider(provider);
        return key != null && prefs.getBoolean(key, false);
    }

    private String keyForProvider(String provider) {
        if (provider == null) return null;
        switch (provider.toLowerCase()) {
            case "google": return KEY_OAUTH_GOOGLE;
            case "github": return KEY_OAUTH_GITHUB;
            case "apple": return KEY_OAUTH_APPLE;
            case "twitter":
            case "x": return KEY_OAUTH_X;
            case "facebook": return KEY_OAUTH_FACEBOOK;
            default: return null;
        }
    }

    public boolean isDarkMode() {
        return prefs.getBoolean(KEY_DARK_MODE, true);
    }

    public void setDarkMode(boolean dark) {
        prefs.edit().putBoolean(KEY_DARK_MODE, dark).apply();
    }

    public float getFontScale() {
        return prefs.getFloat(KEY_FONT_SCALE, 1.0f);
    }

    public void setFontScale(float scale) {
        prefs.edit().putFloat(KEY_FONT_SCALE, scale).apply();
    }

    public boolean isHdMediaDefault() {
        return prefs.getBoolean(KEY_HD_MEDIA, false);
    }

    public void setHdMediaDefault(boolean hd) {
        prefs.edit().putBoolean(KEY_HD_MEDIA, hd).apply();
    }

    public String getLanguage() {
        return prefs.getString(KEY_LANGUAGE, "ar");
    }

    public void setLanguage(String lang) {
        prefs.edit().putString(KEY_LANGUAGE, lang).apply();
    }

    private String normalizeUrl(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}
