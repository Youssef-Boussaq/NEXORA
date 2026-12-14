package com.nexora.app.feature.security.ui;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.nexora.app.core.common.Event;
import com.nexora.app.core.time.Clock;
import com.nexora.app.feature.security.data.DataEraser;
import com.nexora.app.feature.security.domain.AppLock;
import com.nexora.app.feature.security.domain.PinPolicy;

/** The lock screen: collects the digits, checks them and reports wrong PINs and pauses. */
public class LockViewModel extends ViewModel {

    /** What the lock screen shows. The digits themselves are never part of it, only how many there are. */
    public static final class UiState {
        public final int pinLength;
        public final int entered;
        public final boolean wrongPin;
        public final int attemptsLeft;
        /** Wall-clock time when typing is allowed again, or 0 when it is allowed now. */
        public final long pausedUntilMillis;
        public final boolean biometricEnabled;
        public final boolean busy;

        UiState(int pinLength, int entered, boolean wrongPin, int attemptsLeft, long pausedUntilMillis,
                boolean biometricEnabled, boolean busy) {
            this.pinLength = pinLength;
            this.entered = entered;
            this.wrongPin = wrongPin;
            this.attemptsLeft = attemptsLeft;
            this.pausedUntilMillis = pausedUntilMillis;
            this.biometricEnabled = biometricEnabled;
            this.busy = busy;
        }
    }

    private final AppLock appLock;
    private final DataEraser eraser;
    private final Clock clock;
    private final MutableLiveData<UiState> state = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> erased = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> eraseFailed = new MutableLiveData<>();
    private final StringBuilder digits = new StringBuilder();
    private boolean wrongPin;
    private int attemptsLeft;
    private boolean busy;

    public LockViewModel(@NonNull AppLock appLock, @NonNull DataEraser eraser, @NonNull Clock clock) {
        this.appLock = appLock;
        this.eraser = eraser;
        this.clock = clock;
        publish();
    }

    @NonNull public LiveData<UiState> getState() { return state; }

    /** Fires after everything was erased; the screen then restarts the app. */
    @NonNull public LiveData<Event<Boolean>> getErased() { return erased; }

    @NonNull public LiveData<Event<Boolean>> getEraseFailed() { return eraseFailed; }

    public long nowMillis() {
        return clock.nowMillis();
    }

    /** Called when the lock screen appears and every second during a pause. */
    public void refresh() {
        publish();
    }

    public void onDigit(int digit) {
        AppLock.State settings = lockState();
        if (busy || paused() > 0 || digit < 0 || digit > 9 || digits.length() >= settings.pinLength) {
            return;
        }
        wrongPin = false;
        digits.append((char) ('0' + digit));
        if (digits.length() < settings.pinLength) {
            publish();
            return;
        }
        String pin = digits.toString();
        busy = true;
        publish();
        appLock.unlock(pin, result -> {
            busy = false;
            digits.setLength(0);
            AppLock.Attempt attempt = result.getValue();
            if (attempt != null && attempt.outcome == AppLock.Outcome.WRONG) {
                wrongPin = true;
                attemptsLeft = attempt.attemptsLeft;
            } else {
                wrongPin = false;
            }
            publish(); // after a right PIN the lock itself goes away; after a pause the countdown starts
        });
    }

    public void onBackspace() {
        if (busy || digits.length() == 0) {
            return;
        }
        digits.setLength(digits.length() - 1);
        wrongPin = false;
        publish();
    }

    public void onBiometricSuccess() {
        digits.setLength(0);
        wrongPin = false;
        appLock.unlockWithBiometric();
        publish();
    }

    /** "Forgot PIN" after the user confirmed: erase everything. */
    public void eraseEverything() {
        busy = true;
        publish();
        eraser.eraseEverything(result -> {
            busy = false;
            digits.setLength(0);
            if (result.isSuccess()) {
                erased.setValue(new Event<>(true));
            } else {
                eraseFailed.setValue(new Event<>(true));
            }
            publish();
        });
    }

    private long paused() {
        return appLock.lockoutRemainingMillis();
    }

    private AppLock.State lockState() {
        AppLock.State current = appLock.getState().getValue();
        return current != null ? current : new AppLock.State(false, PinPolicy.MIN_LENGTH,
                com.nexora.app.feature.security.domain.AutoLockTimeout.DEFAULT, true, false);
    }

    private void publish() {
        AppLock.State settings = lockState();
        long wait = paused();
        state.setValue(new UiState(settings.pinLength > 0 ? settings.pinLength : PinPolicy.MIN_LENGTH,
                digits.length(), wrongPin && wait == 0, attemptsLeft,
                wait > 0 ? clock.nowMillis() + wait : 0L, settings.biometricEnabled, busy));
    }
}
