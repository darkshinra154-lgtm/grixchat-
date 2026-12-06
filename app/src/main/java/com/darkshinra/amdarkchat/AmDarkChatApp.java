package com.darkshinra.amdarkchat;

import android.app.Application;
import android.content.res.Configuration;

import androidx.appcompat.app.AppCompatDelegate;

import com.darkshinra.amdarkchat.data.local.AppConfigStore;
import com.darkshinra.amdarkchat.utils.NotificationHelper;

import java.util.Locale;

public class AmDarkChatApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        AppConfigStore cfg = AppConfigStore.getInstance(this);
        AppCompatDelegate.setDefaultNightMode(
                cfg.isDarkMode() ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        applyLocale(cfg.getLanguage());
        NotificationHelper.createChannels(this);
    }

    public void applyLocale(String lang) {
        Locale locale = new Locale(lang);
        Locale.setDefault(locale);
        Configuration config = new Configuration(getResources().getConfiguration());
        config.setLocale(locale);
        config.setLayoutDirection(locale);
    }
}
