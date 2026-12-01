package com.nexora.app.core.concurrency;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * App-wide executors. All database writes go through {@link #diskIO()}, a single thread,
 * so writes run in order and never on the main thread.
 */
public final class AppExecutors {

    private final ExecutorService diskIO;
    private final Executor mainThread;

    public AppExecutors() {
        this(Executors.newSingleThreadExecutor(r -> new Thread(r, "nexora-disk-io")),
                new MainThreadExecutor());
    }

    /** For tests: pass direct executors (e.g. {@code Runnable::run}). */
    public AppExecutors(@NonNull ExecutorService diskIO, @NonNull Executor mainThread) {
        this.diskIO = diskIO;
        this.mainThread = mainThread;
    }

    @NonNull
    public ExecutorService diskIO() {
        return diskIO;
    }

    @NonNull
    public Executor mainThread() {
        return mainThread;
    }

    private static final class MainThreadExecutor implements Executor {
        private final Handler handler = new Handler(Looper.getMainLooper());

        @Override
        public void execute(@NonNull Runnable command) {
            handler.post(command);
        }
    }
}
