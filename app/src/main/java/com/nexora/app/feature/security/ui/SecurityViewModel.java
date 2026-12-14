package com.nexora.app.feature.security.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.nexora.app.core.common.Event;
import com.nexora.app.feature.security.domain.AppLock;
import com.nexora.app.feature.security.domain.AutoLockTimeout;
import com.nexora.app.feature.security.domain.PinPolicy;

/** The security part of Settings: turn the lock on or off, change the PIN, and the lock options. */
public class SecurityViewModel extends ViewModel {

    public enum Action { ENABLE, CHANGE, DISABLE }

    /** Outcome of a PIN dialog. Exactly one of {@code invalid}, {@code wrongCurrent}, {@code pausedFor}, {@code failed}
     * is set when the dialog must stay open; none of them set means it worked. */
    public static final class Result {
        @NonNull public final Action action;
        @Nullable public final PinPolicy.Error invalid;
        public final boolean wrongCurrent;
        /** Time left on a pause after too many wrong PINs, or 0. */
        public final long pausedForMillis;
        public final boolean failed;

        Result(@NonNull Action action, @Nullable PinPolicy.Error invalid, boolean wrongCurrent, long pausedForMillis,
               boolean failed) {
            this.action = action;
            this.invalid = invalid;
            this.wrongCurrent = wrongCurrent;
            this.pausedForMillis = pausedForMillis;
            this.failed = failed;
        }

        public boolean isSuccess() {
            return invalid == null && !wrongCurrent && pausedForMillis == 0 && !failed;
        }
    }

    private final AppLock appLock;
    private final MutableLiveData<Event<Result>> results = new MutableLiveData<>();
    private boolean busy;

    public SecurityViewModel(@NonNull AppLock appLock) {
        this.appLock = appLock;
    }

    @NonNull public LiveData<AppLock.State> getState() { return appLock.getState(); }

    @NonNull public LiveData<Event<Result>> getResults() { return results; }

    public void enable(@NonNull String pin, @NonNull String repeat) {
        PinPolicy.Error problem = PinPolicy.validateNew(pin, repeat);
        if (problem != null) {
            results.setValue(new Event<>(new Result(Action.ENABLE, problem, false, 0L, false)));
            return;
        }
        if (busy) return;
        busy = true;
        appLock.enable(pin, saved -> finish(Action.ENABLE, saved.isSuccess() ? null : Boolean.TRUE, null));
    }

    public void changePin(@NonNull String current, @NonNull String pin, @NonNull String repeat) {
        PinPolicy.Error problem = PinPolicy.validateNew(pin, repeat);
        if (problem != null) {
            results.setValue(new Event<>(new Result(Action.CHANGE, problem, false, 0L, false)));
            return;
        }
        if (busy) return;
        busy = true;
        appLock.changePin(current, pin, result -> finish(Action.CHANGE, null, result));
    }

    public void disable(@NonNull String current) {
        if (busy) return;
        busy = true;
        appLock.disable(current, result -> finish(Action.DISABLE, null, result));
    }

    public void setTimeout(@NonNull AutoLockTimeout timeout) {
        AppLock.State current = appLock.getState().getValue();
        if (current == null || current.timeout != timeout) {
            appLock.setTimeout(timeout);
        }
    }

    public void setHideContent(boolean hide) {
        appLock.setHideContent(hide);
    }

    public void setBiometricEnabled(boolean enabled) {
        appLock.setBiometricEnabled(enabled);
    }

    private void finish(@NonNull Action action, @Nullable Boolean saveFailed,
                        @Nullable com.nexora.app.core.common.Result<AppLock.Attempt> check) {
        busy = false;
        boolean failed = saveFailed != null;
        boolean wrong = false;
        long paused = 0L;
        if (check != null) {
            AppLock.Attempt attempt = check.getValue();
            if (!check.isSuccess() || attempt == null) {
                failed = true;
            } else if (attempt.outcome == AppLock.Outcome.WRONG) {
                wrong = true;
            } else if (attempt.outcome == AppLock.Outcome.LOCKED_OUT) {
                paused = attempt.retryAfterMillis;
            }
        }
        results.setValue(new Event<>(new Result(action, null, wrong, paused, failed)));
    }
}
