package com.nexora.app.core.time;

import androidx.annotation.NonNull;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Controllable {@link Clock} for tests. */
public final class FakeClock implements Clock {

    private final ZoneId zone;
    private long nowMillis;

    public FakeClock(@NonNull LocalDateTime start, @NonNull ZoneId zone) {
        this.zone = zone;
        set(start);
    }

    /** Defaults to 2026-03-16 09:00 (a Monday) in Africa/Casablanca. */
    public static FakeClock mondayMorning() {
        return new FakeClock(LocalDateTime.of(2026, 3, 16, 9, 0), ZoneId.of("Africa/Casablanca"));
    }

    public void set(@NonNull LocalDateTime dateTime) {
        nowMillis = dateTime.atZone(zone).toInstant().toEpochMilli();
    }

    public void setDate(@NonNull LocalDate date) {
        set(date.atTime(9, 0));
    }

    public void advanceMillis(long millis) {
        nowMillis += millis;
    }

    @Override
    public long nowMillis() {
        return nowMillis;
    }

    @NonNull
    @Override
    public ZoneId zone() {
        return zone;
    }
}
