package com.nexora.app.feature.security.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.time.FakeClock;
import com.nexora.app.feature.security.FakeLockSettings;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

/** The lock state machine: enabling, unlocking, pauses, auto-lock and changing or removing the PIN. */
public class AppLockTest {

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    private final FakeLockSettings settings = new FakeLockSettings();
    private final FakeClock clock = FakeClock.mondayMorning();
    private AppLock lock;
    private Result<AppLock.Attempt> last;
    private Result<Void> saved;

    @Before
    public void setUp() {
        lock = newLock();
    }

    private AppLock newLock() {
        return new AppLock(settings, new PinHasher(5), clock, FakeLockSettings.directExecutors());
    }

    private void enable(String pin) {
        lock.enable(pin, r -> saved = r);
        assertTrue(saved.isSuccess());
    }

    private AppLock.Attempt unlock(String pin) {
        lock.unlock(pin, r -> last = r);
        return last.getValue();
    }

    private boolean locked() {
        return Boolean.TRUE.equals(lock.isLocked().getValue());
    }

    @Test
    public void withoutAPin_theAppIsNeverLocked() {
        assertFalse(lock.isEnabled());
        assertFalse(locked());
        lock.onBackground();
        clock.advanceMillis(10 * 60_000);
        assertFalse(lock.onForeground());
        assertFalse(locked());
    }

    @Test
    public void enabling_keepsOnlyAHash_andDoesNotLockTheUserOut() {
        enable("1357");
        assertTrue(lock.isEnabled());
        assertFalse(locked()); // they just typed it
        assertEquals(4, settings.pinLength());
        assertNotEquals("1357", settings.pinHash());
        assertTrue(lock.getState().getValue().enabled);
    }

    @Test
    public void aNewProcess_startsLocked_whenAPinExists() {
        enable("1357");
        assertTrue(newLock().isLocked().getValue());
    }

    @Test
    public void rightPin_unlocks() {
        enable("1357");
        lock = newLock();
        assertEquals(AppLock.Outcome.SUCCESS, unlock("1357").outcome);
        assertFalse(locked());
    }

    @Test
    public void wrongPin_staysLocked_andCounts() {
        enable("1357");
        lock = newLock();
        AppLock.Attempt attempt = unlock("0000");
        assertEquals(AppLock.Outcome.WRONG, attempt.outcome);
        assertEquals(4, attempt.attemptsLeft);
        assertTrue(locked());
        assertEquals(3, unlock("1111").attemptsLeft);
        assertEquals(2, settings.failedAttempts());
    }

    @Test
    public void fiveWrongPins_pauseTheNextTry_evenForTheRightPin() {
        enable("1357");
        lock = newLock();
        for (int i = 0; i < 4; i++) assertEquals(AppLock.Outcome.WRONG, unlock("0000").outcome);
        AppLock.Attempt fifth = unlock("0000");
        assertEquals(AppLock.Outcome.LOCKED_OUT, fifth.outcome);
        assertEquals(30_000L, fifth.retryAfterMillis);
        assertEquals(30_000L, lock.lockoutRemainingMillis());

        AppLock.Attempt duringPause = unlock("1357");
        assertEquals(AppLock.Outcome.LOCKED_OUT, duringPause.outcome);
        assertTrue(locked());
        assertEquals(5, settings.failedAttempts()); // the blocked try is not counted
    }

    @Test
    public void afterThePause_theRightPinWorks_andResetsTheCount() {
        enable("1357");
        lock = newLock();
        for (int i = 0; i < 5; i++) unlock("0000");
        clock.advanceMillis(30_000);
        assertEquals(0L, lock.lockoutRemainingMillis());
        assertEquals(AppLock.Outcome.SUCCESS, unlock("1357").outcome);
        assertEquals(0, settings.failedAttempts());
    }

    @Test
    public void theSecondPause_isLonger() {
        enable("1357");
        lock = newLock();
        for (int i = 0; i < 5; i++) unlock("0000");
        clock.advanceMillis(30_000);
        for (int i = 0; i < 4; i++) assertEquals(AppLock.Outcome.WRONG, unlock("0000").outcome);
        AppLock.Attempt tenth = unlock("0000");
        assertEquals(AppLock.Outcome.LOCKED_OUT, tenth.outcome);
        assertEquals(60_000L, tenth.retryAfterMillis);
    }

    // ---- auto-lock ----

    @Test
    public void shortAbsence_doesNotLock_longAbsenceDoes() {
        enable("1357"); // default timeout: 1 minute
        lock.onBackground();
        clock.advanceMillis(30_000);
        assertFalse(lock.onForeground());
        assertFalse(locked());

        lock.onBackground();
        clock.advanceMillis(61_000);
        assertTrue(lock.onForeground());
        assertTrue(locked());
    }

    @Test
    public void immediately_locksOnEveryReturn() {
        enable("1357");
        lock.setTimeout(AutoLockTimeout.IMMEDIATELY);
        lock.onBackground();
        assertTrue(lock.onForeground());
    }

    @Test
    public void foregroundWithoutBackground_changesNothing() {
        enable("1357");
        assertFalse(lock.onForeground());
        assertFalse(locked());
    }

    @Test
    public void backgroundTimeIsUsedOnce() {
        enable("1357");
        lock.setTimeout(AutoLockTimeout.IMMEDIATELY);
        lock.onBackground();
        assertTrue(lock.onForeground());
        assertFalse(lock.onForeground()); // already handled, and already locked
    }

    @Test
    public void aClockSetBackwards_stillLocks() {
        enable("1357");
        lock.setTimeout(AutoLockTimeout.FIFTEEN_MINUTES);
        lock.onBackground();
        clock.advanceMillis(-3_600_000);
        assertTrue(lock.onForeground());
    }

    @Test
    public void whileLocked_goingToTheBackgroundIsNotRecorded() {
        enable("1357");
        lock = newLock(); // locked
        lock.onBackground();
        assertFalse(lock.onForeground());
        assertTrue(locked());
    }

    // ---- fingerprint ----

    @Test
    public void fingerprint_unlocksOnlyWhenTurnedOn() {
        enable("1357");
        lock = newLock();
        lock.unlockWithBiometric();
        assertTrue(locked());
        lock.setBiometricEnabled(true);
        lock.unlockWithBiometric();
        assertFalse(locked());
    }

    @Test
    public void fingerprint_clearsThePause() {
        enable("1357");
        lock.setBiometricEnabled(true);
        lock = newLock();
        for (int i = 0; i < 5; i++) unlock("0000");
        assertEquals(30_000L, lock.lockoutRemainingMillis());
        lock.unlockWithBiometric();
        assertFalse(locked());
        assertEquals(0L, lock.lockoutRemainingMillis());
    }

    // ---- changing the lock ----

    @Test
    public void changingThePin_needsTheCurrentOne() {
        enable("1357");
        lock.changePin("0000", "2468", r -> last = r);
        assertEquals(AppLock.Outcome.WRONG, last.getValue().outcome);
        lock = newLock();
        assertEquals(AppLock.Outcome.SUCCESS, unlock("1357").outcome); // still the old PIN

        lock.changePin("1357", "2468", r -> last = r);
        assertEquals(AppLock.Outcome.SUCCESS, last.getValue().outcome);
        lock = newLock();
        assertEquals(AppLock.Outcome.WRONG, unlock("1357").outcome);
        assertEquals(AppLock.Outcome.SUCCESS, unlock("2468").outcome);
    }

    @Test
    public void changingToALongerPin_updatesTheLength() {
        enable("1357");
        lock.changePin("1357", "246802", r -> last = r);
        assertEquals(6, settings.pinLength());
        assertEquals(6, lock.getState().getValue().pinLength);
    }

    @Test
    public void turningTheLockOff_needsThePin_andClearsEverything() {
        enable("1357");
        lock.setBiometricEnabled(true);
        lock.disable("0000", r -> last = r);
        assertEquals(AppLock.Outcome.WRONG, last.getValue().outcome);
        assertTrue(lock.isEnabled());

        lock.disable("1357", r -> last = r);
        assertEquals(AppLock.Outcome.SUCCESS, last.getValue().outcome);
        assertFalse(lock.isEnabled());
        assertFalse(locked());
        assertFalse(lock.getState().getValue().enabled);
        assertFalse(settings.biometricEnabled());
        assertNull(settings.pinHash());
        assertFalse(newLock().isLocked().getValue());
    }

    @Test
    public void afterErasingData_thereIsNoLock() {
        enable("1357");
        lock = newLock();
        lock.resetAfterErase();
        assertFalse(lock.isEnabled());
        assertFalse(locked());
        assertEquals(0, settings.failedAttempts());
    }

    @Test
    public void hidingContent_isOnByDefault_andOnlyAppliesWhileTheLockIsOn() {
        assertFalse(lock.getState().getValue().secureWindow()); // no lock, nothing to hide
        enable("1357");
        assertTrue(lock.getState().getValue().secureWindow());
        lock.setHideContent(false);
        assertFalse(lock.getState().getValue().secureWindow());
    }
}
