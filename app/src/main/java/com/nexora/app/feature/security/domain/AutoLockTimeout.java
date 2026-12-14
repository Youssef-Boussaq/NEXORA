package com.nexora.app.feature.security.domain;

import androidx.annotation.NonNull;

/** How long NEXORA may stay in the background before it asks for the PIN again. */
public enum AutoLockTimeout {
    IMMEDIATELY(0L),
    ONE_MINUTE(60_000L),
    FIVE_MINUTES(5 * 60_000L),
    FIFTEEN_MINUTES(15 * 60_000L);

    public static final AutoLockTimeout DEFAULT = ONE_MINUTE;

    private final long millis;

    AutoLockTimeout(long millis) {
        this.millis = millis;
    }

    public long millis() {
        return millis;
    }

    /**
     * True when the app has been away long enough. A clock that moved backwards counts as "long enough":
     * changing the time must never be a way around the lock.
     */
    public boolean shouldLock(long backgroundedAtMillis, long nowMillis) {
        long away = nowMillis - backgroundedAtMillis;
        return away < 0 || away >= millis;
    }

    @NonNull
    public static AutoLockTimeout fromName(String name) {
        for (AutoLockTimeout value : values()) {
            if (value.name().equals(name)) {
                return value;
            }
        }
        return DEFAULT;
    }
}
