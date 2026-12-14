package com.nexora.app.feature.security.domain;

/**
 * Pauses after wrong PINs: every fifth wrong PIN in a row blocks the next try for 30 seconds, then 1, 2, 4 ...
 * minutes, up to 15 minutes. A correct PIN or fingerprint resets the count.
 */
public final class LockoutPolicy {

    public static final int ATTEMPTS_PER_ROUND = 5;
    public static final long FIRST_PAUSE_MILLIS = 30_000L;
    public static final long MAX_PAUSE_MILLIS = 15 * 60_000L;

    private LockoutPolicy() {
    }

    /** The pause that starts right after {@code failedAttempts} wrong PINs, or 0 when no pause is due. */
    public static long pauseAfter(int failedAttempts) {
        if (failedAttempts < ATTEMPTS_PER_ROUND || failedAttempts % ATTEMPTS_PER_ROUND != 0) {
            return 0L;
        }
        int round = failedAttempts / ATTEMPTS_PER_ROUND - 1; // 0 for the first pause
        if (round >= 6) {
            return MAX_PAUSE_MILLIS;
        }
        return Math.min(MAX_PAUSE_MILLIS, FIRST_PAUSE_MILLIS << round);
    }

    /** Wrong PINs still allowed before the next pause. */
    public static int attemptsLeft(int failedAttempts) {
        return ATTEMPTS_PER_ROUND - (failedAttempts % ATTEMPTS_PER_ROUND);
    }

    /**
     * Time still to wait. Capped at the longest pause, so a clock set far ahead and back again can never
     * lock the owner out for days.
     */
    public static long remaining(long lockedUntilMillis, long nowMillis) {
        long left = lockedUntilMillis - nowMillis;
        if (left <= 0) {
            return 0L;
        }
        return Math.min(left, MAX_PAUSE_MILLIS);
    }
}
