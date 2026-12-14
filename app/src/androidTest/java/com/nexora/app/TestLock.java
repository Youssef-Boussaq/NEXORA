package com.nexora.app;

import androidx.test.platform.app.InstrumentationRegistry;

import com.nexora.app.di.AppContainer;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** The app lock is global state: tests that touch it set it up and always put it back. */
public final class TestLock {

    private TestLock() {
    }

    /** Turns the lock off and forgets the PIN. */
    public static void reset(AppContainer container) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> container.appLock().resetAfterErase());
    }

    /** Turns the lock on with this PIN and leaves the app unlocked. Waits for the hashing to finish. */
    public static void enable(AppContainer container, String pin) throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(
                () -> container.appLock().enable(pin, result -> done.countDown()));
        if (!done.await(60, TimeUnit.SECONDS)) {
            throw new AssertionError("the PIN was not saved");
        }
    }

    public static void lockNow(AppContainer container) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> container.appLock().lockNow());
    }
}
