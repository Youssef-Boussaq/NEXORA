package com.nexora.app.feature.backup.domain;

import androidx.annotation.NonNull;

/** Why a backup could not be read or restored. */
public final class BackupException extends RuntimeException {

    public enum Reason {
        /** The file is not a NEXORA backup (or not readable text). */
        NOT_A_BACKUP,
        /** The backup was made by a newer version of NEXORA. */
        NEWER_VERSION,
        /** The backup is encrypted and no password was given. */
        PASSWORD_REQUIRED,
        /** The password is wrong, or the encrypted file was changed. */
        WRONG_PASSWORD,
        /** The file is a backup but its content does not fit this app. */
        CORRUPT,
        /** The file is larger than a backup can reasonably be. */
        TOO_LARGE
    }

    @NonNull
    private final Reason reason;

    public BackupException(@NonNull Reason reason, @NonNull String message) {
        super(message);
        this.reason = reason;
    }

    @NonNull
    public Reason getReason() {
        return reason;
    }
}
