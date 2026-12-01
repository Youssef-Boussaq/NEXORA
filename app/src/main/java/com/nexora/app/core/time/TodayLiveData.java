package com.nexora.app.core.time;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;

/**
 * Emits today's date and re-emits when the day changes (midnight, manual time change or time-zone change)
 * while it has active observers. "Today"-based queries should {@code switchMap} on this so they roll over.
 */
public final class TodayLiveData extends LiveData<LocalDate> {

    private final Context appContext;
    private final Clock clock;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable midnightTick = this::refresh;

    private final BroadcastReceiver timeChangeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refresh();
        }
    };

    public TodayLiveData(@NonNull Context context, @NonNull Clock clock) {
        this.appContext = context.getApplicationContext();
        this.clock = clock;
        setValue(clock.today());
    }

    @Override
    protected void onActive() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_DATE_CHANGED);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        ContextCompat.registerReceiver(appContext, timeChangeReceiver, filter,
                ContextCompat.RECEIVER_NOT_EXPORTED);
        refresh();
    }

    @Override
    protected void onInactive() {
        appContext.unregisterReceiver(timeChangeReceiver);
        mainHandler.removeCallbacks(midnightTick);
    }

    private void refresh() {
        LocalDate today = clock.today();
        if (!today.equals(getValue())) {
            setValue(today);
        }
        scheduleMidnightTick();
    }

    private void scheduleMidnightTick() {
        mainHandler.removeCallbacks(midnightTick);
        ZonedDateTime now = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(clock.nowMillis()), clock.zone());
        ZonedDateTime nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(clock.zone());
        // Small margin so the tick lands safely after midnight.
        long delayMillis = Duration.between(now, nextMidnight).toMillis() + 1_000L;
        mainHandler.postDelayed(midnightTick, delayMillis);
    }
}
