package com.nexora.app.feature.security.domain;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.time.Clock;

/**
 * The app lock for the running process. It knows whether a PIN is set, whether the app is locked right now,
 * and when it must lock again. PIN hashing and comparing run on the disk thread; every callback and every
 * LiveData change happens on the main thread.
 */
public final class AppLock {

    public enum Outcome { SUCCESS, WRONG, LOCKED_OUT }

    /** Result of checking a PIN. */
    public static final class Attempt {
        @NonNull public final Outcome outcome;
        /** Wrong PINs still allowed before a pause (only for {@link Outcome#WRONG}). */
        public final int attemptsLeft;
        /** Time to wait (only for {@link Outcome#LOCKED_OUT}). */
        public final long retryAfterMillis;

        Attempt(@NonNull Outcome outcome, int attemptsLeft, long retryAfterMillis) {
            this.outcome = outcome;
            this.attemptsLeft = attemptsLeft;
            this.retryAfterMillis = retryAfterMillis;
        }
    }

    /** Immutable snapshot of the lock settings, for the screens. */
    public static final class State {
        public final boolean enabled;
        public final int pinLength;
        @NonNull public final AutoLockTimeout timeout;
        public final boolean hideContent;
        public final boolean biometricEnabled;

        public State(boolean enabled, int pinLength, @NonNull AutoLockTimeout timeout, boolean hideContent,
              boolean biometricEnabled) {
            this.enabled = enabled;
            this.pinLength = pinLength;
            this.timeout = timeout;
            this.hideContent = hideContent;
            this.biometricEnabled = biometricEnabled;
        }

        /** True when the window must be hidden from screenshots and the recent-apps list. */
        public boolean secureWindow() {
            return enabled && hideContent;
        }
    }

    private static final long NOT_BACKGROUNDED = Long.MIN_VALUE;

    private final LockSettings settings;
    private final PinHasher hasher;
    private final Clock clock;
    private final AppExecutors executors;
    private final MutableLiveData<Boolean> locked = new MutableLiveData<>();
    private final MutableLiveData<State> state = new MutableLiveData<>();
    private long backgroundedAt = NOT_BACKGROUNDED;

    /** A new process starts locked whenever a PIN exists. */
    public AppLock(@NonNull LockSettings settings, @NonNull PinHasher hasher, @NonNull Clock clock,
                   @NonNull AppExecutors executors) {
        this.settings = settings;
        this.hasher = hasher;
        this.clock = clock;
        this.executors = executors;
        locked.setValue(settings.hasPin());
        state.setValue(snapshot());
    }

    @NonNull public LiveData<Boolean> isLocked() { return locked; }

    @NonNull public LiveData<State> getState() { return state; }

    public boolean isEnabled() {
        return settings.hasPin();
    }

    /** Time left on a pause after too many wrong PINs, or 0. */
    public long lockoutRemainingMillis() {
        return LockoutPolicy.remaining(settings.lockedUntilMillis(), clock.nowMillis());
    }

    // ---- going to the background and coming back -------------------------------------------------------------

    /** Call when the app's last screen stops (not for a rotation). */
    @MainThread
    public void onBackground() {
        if (isEnabled() && !Boolean.TRUE.equals(locked.getValue())) {
            backgroundedAt = clock.nowMillis();
        }
    }

    /** Call when the app's screen starts. @return true when this call locked the app */
    @MainThread
    public boolean onForeground() {
        long since = backgroundedAt;
        backgroundedAt = NOT_BACKGROUNDED;
        if (since == NOT_BACKGROUNDED || !isEnabled() || Boolean.TRUE.equals(locked.getValue())) {
            return false;
        }
        if (settings.timeout().shouldLock(since, clock.nowMillis())) {
            locked.setValue(true);
            return true;
        }
        return false;
    }

    /** Closes the lock right now, as if the app had been away for long enough. */
    @MainThread
    public void lockNow() {
        if (isEnabled()) {
            locked.setValue(true);
        }
    }

    // ---- unlocking --------------------------------------------------------------------------------------------

    /** Checks the PIN and, when it is right, unlocks the app. */
    @MainThread
    public void unlock(@NonNull String pin, @NonNull ResultCallback<Attempt> callback) {
        check(pin, result -> {
            Attempt attempt = result.getValue();
            if (attempt != null && attempt.outcome == Outcome.SUCCESS) {
                locked.setValue(false);
            }
            callback.onResult(result);
        });
    }

    /** Fingerprint accepted: unlocks and clears the wrong-PIN count. */
    @MainThread
    public void unlockWithBiometric() {
        if (isEnabled() && settings.biometricEnabled() && Boolean.TRUE.equals(locked.getValue())) {
            settings.setFailures(0, 0L);
            locked.setValue(false);
        }
    }

    /** Checks the PIN without changing the locked state (used before changing settings). */
    @MainThread
    public void verify(@NonNull String pin, @NonNull ResultCallback<Attempt> callback) {
        check(pin, callback);
    }

    // ---- changing the lock ------------------------------------------------------------------------------------

    /** Turns the lock on with a new PIN. The caller has already checked it with {@link PinPolicy}. */
    @MainThread
    public void enable(@NonNull String pin, @NonNull ResultCallback<Void> callback) {
        executors.diskIO().execute(() -> {
            Result<Void> result;
            try {
                storePin(pin);
                settings.setFailures(0, 0L);
                result = Result.success(null);
            } catch (RuntimeException e) {
                result = Result.failure(e);
            }
            Result<Void> done = result;
            executors.mainThread().execute(() -> {
                if (done.isSuccess()) {
                    publish();
                }
                callback.onResult(done);
            });
        });
    }

    /** Replaces the PIN after checking the current one. */
    @MainThread
    public void changePin(@NonNull String current, @NonNull String newPin, @NonNull ResultCallback<Attempt> callback) {
        check(current, result -> {
            Attempt attempt = result.getValue();
            if (attempt != null && attempt.outcome == Outcome.SUCCESS) {
                enable(newPin, saved -> callback.onResult(saved.isSuccess() ? result
                        : Result.failure(saved.getError() == null ? new IllegalStateException() : saved.getError())));
            } else {
                callback.onResult(result);
            }
        });
    }

    /** Turns the lock off after checking the PIN. */
    @MainThread
    public void disable(@NonNull String pin, @NonNull ResultCallback<Attempt> callback) {
        check(pin, result -> {
            Attempt attempt = result.getValue();
            if (attempt != null && attempt.outcome == Outcome.SUCCESS) {
                settings.clearAll();
                locked.setValue(false);
                publish();
            }
            callback.onResult(result);
        });
    }

    /** After all data was erased: no PIN, no lock. */
    @MainThread
    public void resetAfterErase() {
        settings.clearAll();
        backgroundedAt = NOT_BACKGROUNDED;
        locked.setValue(false);
        publish();
    }

    @MainThread
    public void setTimeout(@NonNull AutoLockTimeout timeout) {
        settings.setTimeout(timeout);
        publish();
    }

    @MainThread
    public void setHideContent(boolean hide) {
        settings.setHideContent(hide);
        publish();
    }

    @MainThread
    public void setBiometricEnabled(boolean enabled) {
        settings.setBiometricEnabled(enabled);
        publish();
    }

    // ---- internals --------------------------------------------------------------------------------------------

    private void check(@NonNull String pin, @NonNull ResultCallback<Attempt> callback) {
        executors.diskIO().execute(() -> {
            Result<Attempt> result;
            try {
                result = Result.success(checkNow(pin));
            } catch (RuntimeException e) {
                result = Result.failure(e);
            }
            Result<Attempt> done = result;
            executors.mainThread().execute(() -> callback.onResult(done));
        });
    }

    private Attempt checkNow(String pin) {
        long wait = LockoutPolicy.remaining(settings.lockedUntilMillis(), clock.nowMillis());
        if (wait > 0) {
            return new Attempt(Outcome.LOCKED_OUT, 0, wait);
        }
        String salt = settings.pinSalt();
        String hash = settings.pinHash();
        if (salt != null && hash != null && hasher.matches(pin, salt, hash)) {
            settings.setFailures(0, 0L);
            return new Attempt(Outcome.SUCCESS, 0, 0L);
        }
        int failures = settings.failedAttempts() + 1;
        long pause = LockoutPolicy.pauseAfter(failures);
        settings.setFailures(failures, pause > 0 ? clock.nowMillis() + pause : 0L);
        if (pause > 0) {
            return new Attempt(Outcome.LOCKED_OUT, 0, pause);
        }
        return new Attempt(Outcome.WRONG, LockoutPolicy.attemptsLeft(failures), 0L);
    }

    private void storePin(String pin) {
        String salt = hasher.newSalt();
        settings.savePin(pin.length(), salt, hasher.hash(pin, salt));
    }

    private State snapshot() {
        return new State(settings.hasPin(), settings.pinLength(), settings.timeout(), settings.hideContent(),
                settings.biometricEnabled());
    }

    private void publish() {
        state.setValue(snapshot());
    }
}
