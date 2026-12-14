package com.nexora.app.feature.backup.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.feature.backup.domain.BackupSnapshot;

import java.io.InputStream;
import java.io.OutputStream;

/**
 * Saves the data to a file and brings it back, and writes spreadsheet exports. Everything runs on the disk
 * thread and reports on the main thread; failures carry a {@code BackupException} when the cause is known.
 * Streams passed in are closed by the repository.
 */
public interface BackupRepository {

    /** Writes a backup of everything. A non-empty password encrypts it. The password array is wiped afterwards. */
    void createBackup(@NonNull OutputStream out, @Nullable char[] password,
                      @NonNull ResultCallback<BackupSnapshot.Summary> callback);

    /** Reads the file's text (refusing files that are much too large). */
    void readText(@NonNull InputStream in, @NonNull ResultCallback<String> callback);

    /**
     * Decrypts (when needed) and checks a backup. Fails with PASSWORD_REQUIRED, WRONG_PASSWORD, NOT_A_BACKUP,
     * NEWER_VERSION or CORRUPT. Nothing is changed.
     */
    void open(@NonNull String fileText, @Nullable char[] password, @NonNull ResultCallback<BackupSnapshot> callback);

    /**
     * Replaces all data with the backup, all or nothing: if anything is wrong the current data stays untouched.
     * Afterwards reminders are rebuilt and the saved theme is applied.
     */
    void restore(@NonNull BackupSnapshot snapshot, @NonNull ResultCallback<Void> callback);

    /** Writes all transactions as CSV; the result is the number of rows. */
    void exportTransactionsCsv(@NonNull OutputStream out, @NonNull ResultCallback<Integer> callback);

    /** Writes all tasks as CSV; the result is the number of rows. */
    void exportTasksCsv(@NonNull OutputStream out, @NonNull ResultCallback<Integer> callback);

    /** Epoch millis of the last saved backup, or 0 when none was made. */
    long lastBackupAtMillis();
}
