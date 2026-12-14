package com.nexora.app.feature.security.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** What a PIN must look like: 4 to 6 digits, not the same digit repeated. */
public final class PinPolicy {

    public static final int MIN_LENGTH = 4;
    public static final int MAX_LENGTH = 6;

    public enum Error { TOO_SHORT, TOO_LONG, NOT_DIGITS, TOO_SIMPLE, MISMATCH }

    private PinPolicy() {
    }

    /** @return the first problem with a new PIN, or null when it is acceptable */
    @Nullable
    public static Error validate(@Nullable String pin) {
        if (pin == null || pin.length() < MIN_LENGTH) {
            return pin != null && !isDigits(pin) ? Error.NOT_DIGITS : Error.TOO_SHORT;
        }
        if (pin.length() > MAX_LENGTH) {
            return Error.TOO_LONG;
        }
        if (!isDigits(pin)) {
            return Error.NOT_DIGITS;
        }
        if (isRepeatedDigit(pin)) {
            return Error.TOO_SIMPLE;
        }
        return null;
    }

    /** Like {@link #validate} and also checks that the second entry matches. */
    @Nullable
    public static Error validateNew(@Nullable String pin, @Nullable String repeat) {
        Error problem = validate(pin);
        if (problem != null) {
            return problem;
        }
        return pin.equals(repeat) ? null : Error.MISMATCH;
    }

    private static boolean isDigits(@NonNull String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }

    private static boolean isRepeatedDigit(@NonNull String text) {
        for (int i = 1; i < text.length(); i++) {
            if (text.charAt(i) != text.charAt(0)) {
                return false;
            }
        }
        return true;
    }
}
