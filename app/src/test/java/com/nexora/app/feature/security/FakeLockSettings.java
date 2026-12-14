package com.nexora.app.feature.security;

import androidx.annotation.Nullable;

import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.feature.security.domain.AutoLockTimeout;
import com.nexora.app.feature.security.domain.LockSettings;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;

/** In-memory {@link LockSettings} for tests, plus executors that run everything immediately. */
public final class FakeLockSettings implements LockSettings {

    private String hash;
    private String salt;
    private int length;
    private AutoLockTimeout timeout = AutoLockTimeout.DEFAULT;
    private boolean hide = true;
    private boolean biometric;
    private int failed;
    private long lockedUntil;

    @Override public boolean hasPin() { return hash != null && salt != null; }
    @Override public int pinLength() { return length; }
    @Nullable @Override public String pinSalt() { return salt; }
    @Nullable @Override public String pinHash() { return hash; }
    @Override public void savePin(int length, String salt, String hash) { this.length = length; this.salt = salt; this.hash = hash; }
    @Override public AutoLockTimeout timeout() { return timeout; }
    @Override public void setTimeout(AutoLockTimeout timeout) { this.timeout = timeout; }
    @Override public boolean hideContent() { return hide; }
    @Override public void setHideContent(boolean hide) { this.hide = hide; }
    @Override public boolean biometricEnabled() { return biometric; }
    @Override public void setBiometricEnabled(boolean enabled) { this.biometric = enabled; }
    @Override public int failedAttempts() { return failed; }
    @Override public long lockedUntilMillis() { return lockedUntil; }
    @Override public void setFailures(int failedAttempts, long lockedUntilMillis) { failed = failedAttempts; lockedUntil = lockedUntilMillis; }

    @Override
    public void clearAll() {
        hash = null;
        salt = null;
        length = 0;
        timeout = AutoLockTimeout.DEFAULT;
        hide = true;
        biometric = false;
        failed = 0;
        lockedUntil = 0L;
    }

    private static final class DirectExecutorService extends AbstractExecutorService {
        @Override public void shutdown() { }
        @Override public List<Runnable> shutdownNow() { return new ArrayList<>(); }
        @Override public boolean isShutdown() { return false; }
        @Override public boolean isTerminated() { return false; }
        @Override public boolean awaitTermination(long timeout, TimeUnit unit) { return true; }
        @Override public void execute(Runnable command) { command.run(); }
    }

    public static AppExecutors directExecutors() {
        return new AppExecutors(new DirectExecutorService(), Runnable::run);
    }
}
