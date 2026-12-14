package com.nexora.app.feature.security.data;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.feature.security.domain.AutoLockTimeout;
import com.nexora.app.feature.security.domain.LockSettings;

/** Lock state in a private preferences file. The PIN is stored only as a salted hash. */
public final class PrefsLockSettings implements LockSettings {

    private static final String PREFS = "nexora_lock";
    private static final String KEY_HASH = "pin_hash";
    private static final String KEY_SALT = "pin_salt";
    private static final String KEY_LENGTH = "pin_length";
    private static final String KEY_TIMEOUT = "timeout";
    private static final String KEY_HIDE = "hide_content";
    private static final String KEY_BIOMETRIC = "biometric";
    private static final String KEY_FAILED = "failed_attempts";
    private static final String KEY_LOCKED_UNTIL = "locked_until";

    private final SharedPreferences preferences;

    public PrefsLockSettings(@NonNull Context context) {
        this.preferences = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    @Override
    public boolean hasPin() {
        return preferences.getString(KEY_HASH, null) != null && preferences.getString(KEY_SALT, null) != null;
    }

    @Override
    public int pinLength() {
        return preferences.getInt(KEY_LENGTH, 0);
    }

    @Nullable
    @Override
    public String pinSalt() {
        return preferences.getString(KEY_SALT, null);
    }

    @Nullable
    @Override
    public String pinHash() {
        return preferences.getString(KEY_HASH, null);
    }

    @Override
    public void savePin(int length, String salt, String hash) {
        preferences.edit().putInt(KEY_LENGTH, length).putString(KEY_SALT, salt).putString(KEY_HASH, hash).commit();
    }

    @Override
    public AutoLockTimeout timeout() {
        return AutoLockTimeout.fromName(preferences.getString(KEY_TIMEOUT, null));
    }

    @Override
    public void setTimeout(AutoLockTimeout timeout) {
        preferences.edit().putString(KEY_TIMEOUT, timeout.name()).apply();
    }

    @Override
    public boolean hideContent() {
        return preferences.getBoolean(KEY_HIDE, true);
    }

    @Override
    public void setHideContent(boolean hide) {
        preferences.edit().putBoolean(KEY_HIDE, hide).apply();
    }

    @Override
    public boolean biometricEnabled() {
        return preferences.getBoolean(KEY_BIOMETRIC, false);
    }

    @Override
    public void setBiometricEnabled(boolean enabled) {
        preferences.edit().putBoolean(KEY_BIOMETRIC, enabled).apply();
    }

    @Override
    public int failedAttempts() {
        return preferences.getInt(KEY_FAILED, 0);
    }

    @Override
    public long lockedUntilMillis() {
        return preferences.getLong(KEY_LOCKED_UNTIL, 0L);
    }

    @Override
    public void setFailures(int failedAttempts, long lockedUntilMillis) {
        preferences.edit().putInt(KEY_FAILED, failedAttempts).putLong(KEY_LOCKED_UNTIL, lockedUntilMillis).commit();
    }

    @Override
    public void clearAll() {
        preferences.edit().clear().commit();
    }
}
