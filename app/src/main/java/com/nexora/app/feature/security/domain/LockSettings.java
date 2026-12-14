package com.nexora.app.feature.security.domain;

import androidx.annotation.Nullable;

/** Where the lock keeps its small amount of state. Implemented with preferences; tests use memory. */
public interface LockSettings {

    boolean hasPin();

    int pinLength();

    @Nullable
    String pinSalt();

    @Nullable
    String pinHash();

    /** Stores a new PIN hash. Must be persisted before it returns. */
    void savePin(int length, String salt, String hash);

    AutoLockTimeout timeout();

    void setTimeout(AutoLockTimeout timeout);

    boolean hideContent();

    void setHideContent(boolean hide);

    boolean biometricEnabled();

    void setBiometricEnabled(boolean enabled);

    int failedAttempts();

    long lockedUntilMillis();

    /** Must be persisted before it returns, so killing the app cannot reset the count. */
    void setFailures(int failedAttempts, long lockedUntilMillis);

    /** Removes the PIN and every lock setting. */
    void clearAll();
}
