package com.nexora.app.core.database;

import androidx.annotation.NonNull;

import java.util.concurrent.Callable;

/** Runs several database changes as one: all of them happen, or none. Tests use {@link #direct()}. */
public interface TransactionRunner {

    <T> T call(@NonNull Callable<T> work) throws Exception;

    /** No transaction at all; for unit tests with in-memory fakes. */
    @NonNull
    static TransactionRunner direct() {
        return new TransactionRunner() {
            @Override
            public <T> T call(@NonNull Callable<T> work) throws Exception {
                return work.call();
            }
        };
    }

    /** One Room transaction. */
    @NonNull
    static TransactionRunner of(@NonNull NexoraDatabase database) {
        return new TransactionRunner() {
            @Override
            public <T> T call(@NonNull Callable<T> work) {
                return database.runInTransaction(work);
            }
        };
    }
}
