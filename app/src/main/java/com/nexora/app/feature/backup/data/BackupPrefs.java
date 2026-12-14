package com.nexora.app.feature.backup.data;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

/** Remembers when the last backup was saved, so the screen can say so. */
public final class BackupPrefs {

    private static final String PREFS = "nexora_backup";
    private static final String KEY_LAST = "last_backup_at";

    private final SharedPreferences preferences;

    public BackupPrefs(@NonNull Context context) {
        this.preferences = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Epoch millis of the last saved backup, or 0 when there is none. */
    public long lastBackupAtMillis() {
        return preferences.getLong(KEY_LAST, 0L);
    }

    public void setLastBackupAtMillis(long millis) {
        preferences.edit().putLong(KEY_LAST, millis).apply();
    }
}
