package com.nexora.app.feature.backup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.feature.backup.data.BackupRepository;
import com.nexora.app.feature.backup.domain.BackupException;
import com.nexora.app.feature.backup.domain.BackupSnapshot;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Answers at once and records what it was asked. */
public final class FakeBackupRepository implements BackupRepository {

    public final List<String> calls = new ArrayList<>();
    public long lastBackupAt;
    @Nullable public char[] passwordGiven;
    @Nullable public Throwable failure;
    /** What {@link #open} should do: a reason to fail with, or null to succeed. */
    @Nullable public BackupException.Reason openFailsWith;
    /** The password the fake accepts when {@code openFailsWith} is PASSWORD_REQUIRED. */
    public String rightPassword = "right-password";
    public String fileText = "file text";
    public int exportRows = 3;
    public final BackupSnapshot snapshot = new BackupSnapshot(4, "1.0", 1_790_000_000_000L, new LinkedHashMap<>());

    @Override
    public void createBackup(@NonNull OutputStream out, @Nullable char[] password,
                             @NonNull ResultCallback<BackupSnapshot.Summary> callback) {
        calls.add("createBackup");
        passwordGiven = password == null ? null : password.clone();
        try {
            out.write(1);
            out.close();
        } catch (IOException ignored) {
            // memory stream
        }
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        lastBackupAt = 1_790_000_123_000L;
        callback.onResult(Result.success(snapshot.summary()));
    }

    @Override
    public void readText(@NonNull InputStream in, @NonNull ResultCallback<String> callback) {
        calls.add("readText");
        if (failure != null) {
            callback.onResult(Result.failure(failure));
        } else {
            callback.onResult(Result.success(fileText));
        }
    }

    @Override
    public void open(@NonNull String text, @Nullable char[] password, @NonNull ResultCallback<BackupSnapshot> callback) {
        calls.add("open");
        BackupException.Reason reason = openFailsWith;
        if (reason == BackupException.Reason.PASSWORD_REQUIRED) {
            if (password == null || password.length == 0) {
                callback.onResult(Result.failure(new BackupException(reason, "needs password")));
                return;
            }
            if (!new String(password).equals(rightPassword)) {
                callback.onResult(Result.failure(new BackupException(BackupException.Reason.WRONG_PASSWORD, "wrong")));
                return;
            }
        } else if (reason != null) {
            callback.onResult(Result.failure(new BackupException(reason, "refused")));
            return;
        }
        callback.onResult(Result.success(snapshot));
    }

    @Override
    public void restore(@NonNull BackupSnapshot toRestore, @NonNull ResultCallback<Void> callback) {
        calls.add("restore");
        callback.onResult(failure != null ? Result.failure(failure) : Result.success(null));
    }

    @Override
    public void exportTransactionsCsv(@NonNull OutputStream out, @NonNull ResultCallback<Integer> callback) {
        calls.add("exportTransactions");
        callback.onResult(failure != null ? Result.failure(failure) : Result.success(exportRows));
    }

    @Override
    public void exportTasksCsv(@NonNull OutputStream out, @NonNull ResultCallback<Integer> callback) {
        calls.add("exportTasks");
        callback.onResult(failure != null ? Result.failure(failure) : Result.success(exportRows));
    }

    @Override
    public long lastBackupAtMillis() {
        return lastBackupAt;
    }
}
