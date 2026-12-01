package com.nexora.app.core.time;

import androidx.annotation.NonNull;

import java.time.ZoneId;

/** {@link Clock} backed by the device time. The zone is read on every call so time-zone changes apply immediately. */
public final class DeviceClock implements Clock {

    @Override
    public long nowMillis() {
        return System.currentTimeMillis();
    }

    @NonNull
    @Override
    public ZoneId zone() {
        return ZoneId.systemDefault();
    }
}
