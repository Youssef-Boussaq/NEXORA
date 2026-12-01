package com.nexora.app.core.time;

import androidx.annotation.NonNull;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Single source of "now" for the whole app. Inject it instead of calling
 * {@code System.currentTimeMillis()} or {@code LocalDate.now()} so that rules are testable.
 */
public interface Clock {

    /** Current instant in epoch milliseconds. */
    long nowMillis();

    /** Time zone used to turn instants into calendar dates. */
    @NonNull
    ZoneId zone();

    /** Today's calendar date in {@link #zone()}. */
    @NonNull
    default LocalDate today() {
        return java.time.Instant.ofEpochMilli(nowMillis()).atZone(zone()).toLocalDate();
    }
}
