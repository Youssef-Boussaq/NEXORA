package com.nexora.app.feature.backup.domain;

import androidx.annotation.Nullable;

/** A backup password protects the whole file, so it must be a real one. */
public final class BackupPasswordPolicy {

    public static final int MIN_LENGTH = 8;

    public enum Error { TOO_SHORT, MISMATCH }

    private BackupPasswordPolicy() {
    }

    @Nullable
    public static Error validate(@Nullable String password, @Nullable String repeat) {
        if (password == null || password.length() < MIN_LENGTH) {
            return Error.TOO_SHORT;
        }
        return password.equals(repeat) ? null : Error.MISMATCH;
    }
}
