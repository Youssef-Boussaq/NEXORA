package com.nexora.app.feature.finance.data;

import androidx.annotation.NonNull;

/** A finance rule that stopped a change; the screens turn the reason into a message. */
public final class FinanceException extends RuntimeException {

    public enum Reason {
        /** Cannot be deleted because something still uses it. */
        IN_USE,
        /** Built in, so it cannot be deleted. */
        PROTECTED,
        /** The name is already taken. */
        DUPLICATE,
        /** What was asked does not make sense (same account twice, an amount of zero, an unknown account...). */
        INVALID,
        NOT_FOUND
    }

    @NonNull
    private final Reason reason;

    public FinanceException(@NonNull Reason reason, @NonNull String message) {
        super(message);
        this.reason = reason;
    }

    @NonNull
    public Reason getReason() {
        return reason;
    }
}
