package com.nexora.app.core.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Wraps a one-shot UI effect (snackbar, navigation) exposed through LiveData so it is
 * handled once and not replayed after rotation.
 */
public final class Event<T> {

    private final T content;
    private boolean handled;

    public Event(@NonNull T content) {
        this.content = content;
    }

    /** Returns the content the first time, then {@code null}. */
    @Nullable
    public T getContentIfNotHandled() {
        if (handled) {
            return null;
        }
        handled = true;
        return content;
    }

    /** Returns the content even if already handled. */
    @NonNull
    public T peekContent() {
        return content;
    }
}
