package com.nexora.app.core.common;

import androidx.annotation.NonNull;

/** Receives the outcome of an asynchronous repository operation, always on the main thread. */
public interface ResultCallback<T> {
    void onResult(@NonNull Result<T> result);
}
