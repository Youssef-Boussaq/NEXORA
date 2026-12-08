package com.nexora.app.core.ui;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;

/**
 * Applies the light/dark choice. The choice is also mirrored in preferences so it can be applied before the
 * first screen is drawn, without waiting for the database.
 */
public final class ThemeStore {

    private static final String PREFS = "nexora_theme";
    private static final String KEY = "mode";

    private final SharedPreferences preferences;

    public ThemeStore(@NonNull Context context) {
        this.preferences = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Call once from {@code Application.onCreate}. */
    public void applySaved() {
        AppCompatDelegate.setDefaultNightMode(nightMode(preferences.getString(KEY, "SYSTEM")));
    }

    /** Remembers and applies {@code SYSTEM}, {@code LIGHT} or {@code DARK}. Main thread only. */
    public void apply(@NonNull String mode) {
        preferences.edit().putString(KEY, mode).apply();
        AppCompatDelegate.setDefaultNightMode(nightMode(mode));
    }

    static int nightMode(String mode) {
        if ("LIGHT".equals(mode)) return AppCompatDelegate.MODE_NIGHT_NO;
        if ("DARK".equals(mode)) return AppCompatDelegate.MODE_NIGHT_YES;
        return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
    }
}
