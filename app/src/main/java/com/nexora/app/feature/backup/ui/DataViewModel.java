package com.nexora.app.feature.backup.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.core.common.Result;
import com.nexora.app.core.time.Clock;
import com.nexora.app.feature.backup.data.BackupRepository;
import com.nexora.app.feature.backup.domain.BackupException;
import com.nexora.app.feature.backup.domain.BackupPasswordPolicy;
import com.nexora.app.feature.backup.domain.BackupSnapshot;

import java.io.InputStream;
import java.io.OutputStream;

/** Backup, restore and spreadsheet export. Keeps the steps of a restore (file, password, confirmation). */
public class DataViewModel extends ViewModel {

    public enum Type { BACKUP_SAVED, NEEDS_PASSWORD, WRONG_PASSWORD, CONFIRM_RESTORE, RESTORED, EXPORTED, ERROR }

    /** One thing the screen must tell the user or ask. */
    public static final class Notice {
        @NonNull public final Type type;
        @Nullable public final BackupSnapshot.Summary summary;
        public final int count;
        public final int errorRes;

        Notice(@NonNull Type type, @Nullable BackupSnapshot.Summary summary, int count, int errorRes) {
            this.type = type;
            this.summary = summary;
            this.count = count;
            this.errorRes = errorRes;
        }
    }

    private final BackupRepository repository;
    private final Clock clock;
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<Long> lastBackupAt = new MutableLiveData<>();
    private final MutableLiveData<Event<Notice>> notices = new MutableLiveData<>();

    @Nullable private char[] pendingBackupPassword;
    @Nullable private String pendingFileText;
    @Nullable private BackupSnapshot pendingSnapshot;

    public DataViewModel(@NonNull BackupRepository repository, @NonNull Clock clock) {
        this.repository = repository;
        this.clock = clock;
        lastBackupAt.setValue(repository.lastBackupAtMillis());
    }

    @NonNull public LiveData<Boolean> isBusy() { return busy; }

    /** Epoch millis of the last saved backup, or 0. */
    @NonNull public LiveData<Long> getLastBackupAt() { return lastBackupAt; }

    @NonNull public LiveData<Event<Notice>> getNotices() { return notices; }

    /** A file name such as nexora-backup-2026-12-14.json. */
    @NonNull
    public String suggestedName(@NonNull String prefix, @NonNull String extension) {
        return "nexora-" + prefix + "-" + clock.today() + "." + extension;
    }

    // ---- creating a backup ------------------------------------------------------------------------------------

    /**
     * Step 1: checks the password choice and remembers it until the user picked where to save.
     *
     * @return the problem with the password, or null when the file picker can open
     */
    @Nullable
    public BackupPasswordPolicy.Error prepareBackup(boolean protect, @NonNull String password, @NonNull String repeat) {
        wipePassword();
        if (!protect) {
            return null;
        }
        BackupPasswordPolicy.Error problem = BackupPasswordPolicy.validate(password, repeat);
        if (problem == null) {
            pendingBackupPassword = password.toCharArray();
        }
        return problem;
    }

    /** Step 2: the user picked a place; write the backup there. */
    public void writeBackup(@NonNull OutputStream out) {
        char[] password = pendingBackupPassword;
        pendingBackupPassword = null; // the repository wipes it after use
        busy.setValue(true);
        repository.createBackup(out, password, result -> {
            busy.setValue(false);
            if (result.isSuccess()) {
                lastBackupAt.setValue(repository.lastBackupAtMillis());
                notices.setValue(new Event<>(new Notice(Type.BACKUP_SAVED, result.getValue(), 0, 0)));
            } else {
                fail(result.getError());
            }
        });
    }

    /** The picker was closed without choosing a place. */
    public void cancelBackup() {
        wipePassword();
    }

    // ---- restoring --------------------------------------------------------------------------------------------

    /** Step 1: the user picked a backup file. */
    public void readRestoreFile(@NonNull InputStream in) {
        clearRestore();
        busy.setValue(true);
        repository.readText(in, result -> {
            String text = result.getValue();
            if (!result.isSuccess() || text == null) {
                busy.setValue(false);
                fail(result.getError());
                return;
            }
            pendingFileText = text;
            openPending(null);
        });
    }

    /** Step 2 (only for a protected backup): the user typed its password. */
    public void openWithPassword(@NonNull String password) {
        if (pendingFileText == null) {
            return;
        }
        busy.setValue(true);
        openPending(password.toCharArray());
    }

    private void openPending(@Nullable char[] password) {
        String text = pendingFileText;
        if (text == null) {
            busy.setValue(false);
            return;
        }
        repository.open(text, password, result -> {
            busy.setValue(false);
            BackupSnapshot snapshot = result.getValue();
            if (result.isSuccess() && snapshot != null) {
                pendingSnapshot = snapshot;
                notices.setValue(new Event<>(new Notice(Type.CONFIRM_RESTORE, snapshot.summary(), 0, 0)));
                return;
            }
            Throwable error = result.getError();
            if (error instanceof BackupException) {
                BackupException.Reason reason = ((BackupException) error).getReason();
                if (reason == BackupException.Reason.PASSWORD_REQUIRED) {
                    notices.setValue(new Event<>(new Notice(Type.NEEDS_PASSWORD, null, 0, 0)));
                    return;
                }
                if (reason == BackupException.Reason.WRONG_PASSWORD) {
                    notices.setValue(new Event<>(new Notice(Type.WRONG_PASSWORD, null, 0, 0)));
                    return;
                }
            }
            clearRestore();
            fail(error);
        });
    }

    /** Step 3: the user confirmed that everything will be replaced. */
    public void confirmRestore() {
        BackupSnapshot snapshot = pendingSnapshot;
        if (snapshot == null) {
            return;
        }
        busy.setValue(true);
        repository.restore(snapshot, result -> {
            busy.setValue(false);
            clearRestore();
            if (result.isSuccess()) {
                notices.setValue(new Event<>(new Notice(Type.RESTORED, null, 0, 0)));
            } else {
                fail(result.getError());
            }
        });
    }

    public void cancelRestore() {
        clearRestore();
    }

    // ---- spreadsheet exports ----------------------------------------------------------------------------------

    public void exportTransactions(@NonNull OutputStream out) {
        busy.setValue(true);
        repository.exportTransactionsCsv(out, this::exported);
    }

    public void exportTasks(@NonNull OutputStream out) {
        busy.setValue(true);
        repository.exportTasksCsv(out, this::exported);
    }

    private void exported(@NonNull Result<Integer> result) {
        busy.setValue(false);
        Integer rows = result.getValue();
        if (result.isSuccess() && rows != null) {
            notices.setValue(new Event<>(new Notice(Type.EXPORTED, null, rows, 0)));
        } else {
            fail(result.getError());
        }
    }

    /** The file could not be opened for reading or writing. */
    public void reportFileProblem() {
        wipePassword();
        notices.setValue(new Event<>(new Notice(Type.ERROR, null, 0, R.string.backup_error_generic)));
    }

    // ---- helpers ----------------------------------------------------------------------------------------------

    private void fail(@Nullable Throwable error) {
        int message = R.string.backup_error_generic;
        if (error instanceof BackupException) {
            switch (((BackupException) error).getReason()) {
                case NOT_A_BACKUP: message = R.string.backup_error_not_a_backup; break;
                case NEWER_VERSION: message = R.string.backup_error_newer; break;
                case CORRUPT: message = R.string.backup_error_corrupt; break;
                case TOO_LARGE: message = R.string.backup_error_too_large; break;
                default: break;
            }
        }
        notices.setValue(new Event<>(new Notice(Type.ERROR, null, 0, message)));
    }

    private void clearRestore() {
        pendingFileText = null;
        pendingSnapshot = null;
    }

    private void wipePassword() {
        if (pendingBackupPassword != null) {
            java.util.Arrays.fill(pendingBackupPassword, '\0');
            pendingBackupPassword = null;
        }
    }

    @Override
    protected void onCleared() {
        wipePassword();
        clearRestore();
    }
}
