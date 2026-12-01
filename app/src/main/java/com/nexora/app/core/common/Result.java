package com.nexora.app.core.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/** Outcome of a repository write or other operation that can fail. */
public final class Result<T> {

    @Nullable private final T value;
    @Nullable private final Throwable error;

    private Result(@Nullable T value, @Nullable Throwable error) {
        this.value = value;
        this.error = error;
    }

    @NonNull
    public static <T> Result<T> success(@Nullable T value) {
        return new Result<>(value, null);
    }

    @NonNull
    public static <T> Result<T> failure(@NonNull Throwable error) {
        return new Result<>(null, Objects.requireNonNull(error, "error"));
    }

    public boolean isSuccess() {
        return error == null;
    }

    @Nullable
    public T getValue() {
        return value;
    }

    @Nullable
    public Throwable getError() {
        return error;
    }
}
