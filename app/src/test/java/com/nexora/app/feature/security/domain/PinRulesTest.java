package com.nexora.app.feature.security.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** PIN format, hashing, wrong-PIN pauses and auto-lock timing. */
public class PinRulesTest {

    // ---- format ----

    @Test
    public void pin_acceptsFourToSixDigits() {
        assertNull(PinPolicy.validate("1357"));
        assertNull(PinPolicy.validate("24680"));
        assertNull(PinPolicy.validate("135790"));
    }

    @Test
    public void pin_rejectsBadInput() {
        assertEquals(PinPolicy.Error.TOO_SHORT, PinPolicy.validate(null));
        assertEquals(PinPolicy.Error.TOO_SHORT, PinPolicy.validate(""));
        assertEquals(PinPolicy.Error.TOO_SHORT, PinPolicy.validate("123"));
        assertEquals(PinPolicy.Error.TOO_LONG, PinPolicy.validate("1234567"));
        assertEquals(PinPolicy.Error.NOT_DIGITS, PinPolicy.validate("12a4"));
        assertEquals(PinPolicy.Error.NOT_DIGITS, PinPolicy.validate("12 4"));
        assertEquals(PinPolicy.Error.NOT_DIGITS, PinPolicy.validate("12a"));
        assertEquals(PinPolicy.Error.TOO_SIMPLE, PinPolicy.validate("0000"));
        assertEquals(PinPolicy.Error.TOO_SIMPLE, PinPolicy.validate("777777"));
    }

    @Test
    public void newPin_mustBeRepeatedExactly() {
        assertNull(PinPolicy.validateNew("1357", "1357"));
        assertEquals(PinPolicy.Error.MISMATCH, PinPolicy.validateNew("1357", "1358"));
        assertEquals(PinPolicy.Error.MISMATCH, PinPolicy.validateNew("1357", null));
        assertEquals(PinPolicy.Error.TOO_SHORT, PinPolicy.validateNew("13", "13"));
    }

    // ---- hashing ----

    @Test
    public void hash_isSaltedAndRepeatable() {
        PinHasher hasher = new PinHasher(10);
        String salt = hasher.newSalt();
        String hash = hasher.hash("1357", salt);
        assertEquals(hash, hasher.hash("1357", salt));
        assertNotEquals(hash, hasher.hash("1358", salt));
        assertNotEquals(hash, hasher.hash("1357", hasher.newSalt()));
        assertNotEquals("1357", hash);
    }

    @Test
    public void matches_acceptsOnlyTheRightPin() {
        PinHasher hasher = new PinHasher(10);
        String salt = hasher.newSalt();
        String hash = hasher.hash("1357", salt);
        assertTrue(hasher.matches("1357", salt, hash));
        assertFalse(hasher.matches("1358", salt, hash));
        assertFalse(hasher.matches("", salt, hash));
    }

    @Test
    public void hash_usesTheRealIterationCountByDefault() {
        PinHasher hasher = new PinHasher();
        String salt = hasher.newSalt();
        assertTrue(hasher.matches("2468", salt, hasher.hash("2468", salt)));
        assertEquals(100_000, PinHasher.DEFAULT_ITERATIONS);
    }

    // ---- pauses ----

    @Test
    public void pause_startsEveryFifthWrongPin_andGrows() {
        for (int n = 0; n <= 4; n++) assertEquals(0L, LockoutPolicy.pauseAfter(n));
        assertEquals(30_000L, LockoutPolicy.pauseAfter(5));
        assertEquals(0L, LockoutPolicy.pauseAfter(6));
        assertEquals(60_000L, LockoutPolicy.pauseAfter(10));
        assertEquals(120_000L, LockoutPolicy.pauseAfter(15));
        assertEquals(240_000L, LockoutPolicy.pauseAfter(20));
    }

    @Test
    public void pause_neverExceedsFifteenMinutes() {
        assertEquals(LockoutPolicy.MAX_PAUSE_MILLIS, LockoutPolicy.pauseAfter(50));
        assertEquals(LockoutPolicy.MAX_PAUSE_MILLIS, LockoutPolicy.pauseAfter(5 * 40));
    }

    @Test
    public void attemptsLeft_countsDownWithinARound() {
        assertEquals(5, LockoutPolicy.attemptsLeft(0));
        assertEquals(4, LockoutPolicy.attemptsLeft(1));
        assertEquals(1, LockoutPolicy.attemptsLeft(4));
        assertEquals(5, LockoutPolicy.attemptsLeft(5));
        assertEquals(4, LockoutPolicy.attemptsLeft(6));
    }

    @Test
    public void remainingPause_isCapped_soAMovedClockCannotLockYouOutForDays() {
        assertEquals(0L, LockoutPolicy.remaining(1_000L, 2_000L));
        assertEquals(500L, LockoutPolicy.remaining(2_500L, 2_000L));
        long weekLater = 2_000L + 7L * 24 * 3600 * 1000;
        assertEquals(LockoutPolicy.MAX_PAUSE_MILLIS, LockoutPolicy.remaining(weekLater, 2_000L));
    }

    // ---- auto-lock ----

    @Test
    public void autoLock_waitsForTheChosenTime() {
        long start = 1_000_000L;
        assertTrue(AutoLockTimeout.IMMEDIATELY.shouldLock(start, start));
        assertFalse(AutoLockTimeout.ONE_MINUTE.shouldLock(start, start + 59_999));
        assertTrue(AutoLockTimeout.ONE_MINUTE.shouldLock(start, start + 60_000));
        assertFalse(AutoLockTimeout.FIVE_MINUTES.shouldLock(start, start + 4 * 60_000));
        assertTrue(AutoLockTimeout.FIFTEEN_MINUTES.shouldLock(start, start + 15 * 60_000));
    }

    @Test
    public void autoLock_aClockSetBackwardsLocks() {
        assertTrue(AutoLockTimeout.FIFTEEN_MINUTES.shouldLock(5_000_000L, 1_000L));
    }

    @Test
    public void timeout_fromNameFallsBackToTheDefault() {
        assertEquals(AutoLockTimeout.FIVE_MINUTES, AutoLockTimeout.fromName("FIVE_MINUTES"));
        assertEquals(AutoLockTimeout.DEFAULT, AutoLockTimeout.fromName("nonsense"));
        assertEquals(AutoLockTimeout.DEFAULT, AutoLockTimeout.fromName(null));
    }
}
