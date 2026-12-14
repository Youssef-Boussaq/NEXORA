package com.nexora.app.feature.security.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.core.time.FakeClock;
import com.nexora.app.feature.security.FakeLockSettings;
import com.nexora.app.feature.security.data.DataEraser;
import com.nexora.app.feature.security.domain.AppLock;
import com.nexora.app.feature.security.domain.AutoLockTimeout;
import com.nexora.app.feature.security.domain.PinHasher;
import com.nexora.app.feature.security.domain.PinPolicy;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

/** The lock screen and the security settings screen logic. */
public class SecurityViewModelsTest {

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    private final FakeLockSettings settings = new FakeLockSettings();
    private final FakeClock clock = FakeClock.mondayMorning();
    private AppLock lock;
    private LockViewModel lockScreen;
    private SecurityViewModel security;
    private boolean eraseSucceeds = true;
    private int erased;
    private LockViewModel.UiState state;
    private SecurityViewModel.Result result;
    private boolean erasedEvent;
    private boolean eraseFailedEvent;

    private final DataEraser eraser = new DataEraser() {
        @Override
        public void eraseEverything(ResultCallback<Void> callback) {
            erased++;
            if (eraseSucceeds) {
                lock.resetAfterErase();
                callback.onResult(Result.success(null));
            } else {
                callback.onResult(Result.failure(new RuntimeException("disk full")));
            }
        }
    };

    @Before
    public void setUp() {
        lock = new AppLock(settings, new PinHasher(5), clock, FakeLockSettings.directExecutors());
        lock.enable("1357", r -> { });
        lock = new AppLock(settings, new PinHasher(5), clock, FakeLockSettings.directExecutors()); // a new process: locked
        lockScreen = new LockViewModel(lock, eraser, clock);
        lockScreen.getState().observeForever(s -> state = s);
        lockScreen.getErased().observeForever(e -> erasedEvent |= e.getContentIfNotHandled() != null);
        lockScreen.getEraseFailed().observeForever(e -> eraseFailedEvent |= e.getContentIfNotHandled() != null);
        lock.isLocked().observeForever(l -> { });
        lock.getState().observeForever(s -> { });
        security = new SecurityViewModel(lock);
        security.getResults().observeForever(e -> result = e.getContentIfNotHandled());
    }

    private void type(String digits) {
        for (char c : digits.toCharArray()) lockScreen.onDigit(c - '0');
    }

    private boolean locked() {
        return Boolean.TRUE.equals(lock.isLocked().getValue());
    }

    // ---- lock screen ----

    @Test
    public void lockScreen_showsHowManyDigitsWereTyped_notWhich() {
        assertEquals(4, state.pinLength);
        assertEquals(0, state.entered);
        type("13");
        assertEquals(2, state.entered);
        lockScreen.onBackspace();
        assertEquals(1, state.entered);
    }

    @Test
    public void lockScreen_checksThePinAsSoonAsItIsComplete() {
        type("1357");
        assertFalse(locked());
        assertEquals(0, state.entered);
        assertFalse(state.wrongPin);
    }

    @Test
    public void lockScreen_wrongPin_clearsTheDigits_andSaysHowManyTriesAreLeft() {
        type("1111");
        assertTrue(locked());
        assertTrue(state.wrongPin);
        assertEquals(4, state.attemptsLeft);
        assertEquals(0, state.entered);
        type("1");
        assertFalse(state.wrongPin); // typing again clears the message
    }

    @Test
    public void lockScreen_afterFiveWrongPins_pausesAndIgnoresKeys() {
        for (int i = 0; i < 5; i++) type("1111");
        assertTrue(state.pausedUntilMillis > clock.nowMillis());
        assertEquals(clock.nowMillis() + 30_000, state.pausedUntilMillis);
        type("13");
        assertEquals(0, state.entered);

        clock.advanceMillis(30_000);
        lockScreen.refresh();
        assertEquals(0L, state.pausedUntilMillis);
        type("1357");
        assertFalse(locked());
    }

    @Test
    public void lockScreen_onlyAcceptsDigits_andNoMoreThanThePinLength() {
        lockScreen.onDigit(-1);
        lockScreen.onDigit(10);
        assertEquals(0, state.entered);
    }

    @Test
    public void lockScreen_fingerprint_unlocksWhenTurnedOn() {
        lock.setBiometricEnabled(true);
        lockScreen.refresh();
        assertTrue(state.biometricEnabled);
        lockScreen.onBiometricSuccess();
        assertFalse(locked());
    }

    @Test
    public void forgotPin_erasesEverything_andReportsIt() {
        lockScreen.eraseEverything();
        assertEquals(1, erased);
        assertTrue(erasedEvent);
        assertFalse(locked());
        assertFalse(lock.isEnabled());
    }

    @Test
    public void forgotPin_failure_keepsTheLock() {
        eraseSucceeds = false;
        lockScreen.eraseEverything();
        assertTrue(eraseFailedEvent);
        assertFalse(erasedEvent);
        assertTrue(locked());
        assertTrue(lock.isEnabled());
    }

    // ---- security settings ----

    @Test
    public void settings_turningTheLockOn_checksTheNewPinFirst() {
        lock.resetAfterErase();
        security.enable("12", "12");
        assertEquals(PinPolicy.Error.TOO_SHORT, result.invalid);
        assertFalse(lock.isEnabled());

        security.enable("1357", "1358");
        assertEquals(PinPolicy.Error.MISMATCH, result.invalid);
        assertFalse(lock.isEnabled());

        security.enable("1357", "1357");
        assertTrue(result.isSuccess());
        assertTrue(lock.isEnabled());
    }

    @Test
    public void settings_changingThePin_reportsAWrongCurrentPin() {
        security.changePin("0000", "2468", "2468");
        assertTrue(result.wrongCurrent);
        assertFalse(result.isSuccess());

        security.changePin("1357", "2468", "2468");
        assertTrue(result.isSuccess());
        assertEquals(SecurityViewModel.Action.CHANGE, result.action);
    }

    @Test
    public void settings_turningTheLockOff_needsThePin() {
        security.disable("0000");
        assertTrue(result.wrongCurrent);
        assertTrue(lock.isEnabled());
        security.disable("1357");
        assertTrue(result.isSuccess());
        assertFalse(lock.isEnabled());
    }

    @Test
    public void settings_afterTooManyWrongPins_saysHowLongToWait() {
        for (int i = 0; i < 4; i++) security.disable("0000");
        security.disable("0000");
        assertEquals(30_000L, result.pausedForMillis);
        assertFalse(result.isSuccess());
    }

    @Test
    public void settings_options_arePassedThrough() {
        security.setTimeout(AutoLockTimeout.FIFTEEN_MINUTES);
        security.setHideContent(false);
        security.setBiometricEnabled(true);
        AppLock.State s = security.getState().getValue();
        assertNotNull(s);
        assertEquals(AutoLockTimeout.FIFTEEN_MINUTES, s.timeout);
        assertFalse(s.hideContent);
        assertTrue(s.biometricEnabled);
        assertNull(result);
    }
}
