package com.nexora.app.di;

import android.content.Context;

import androidx.annotation.NonNull;

import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.database.NexoraDatabase;
import com.nexora.app.core.time.Clock;
import com.nexora.app.core.time.DeviceClock;
import com.nexora.app.core.time.TodayLiveData;

/**
 * Manual dependency container, created once in {@link com.nexora.app.NexoraApp}.
 * Repositories are added here as each feature is built; ViewModel factories read from it.
 */
public final class AppContainer {

    private final Clock clock;
    private final AppExecutors executors;
    private final NexoraDatabase database;
    private final TodayLiveData today;

    public AppContainer(@NonNull Context context) {
        Context app = context.getApplicationContext();
        this.clock = new DeviceClock();
        this.executors = new AppExecutors();
        this.database = NexoraDatabase.create(app);
        this.today = new TodayLiveData(app, clock);
    }

    @NonNull
    public Clock clock() {
        return clock;
    }

    @NonNull
    public AppExecutors executors() {
        return executors;
    }

    @NonNull
    public NexoraDatabase database() {
        return database;
    }

    /** Shared "today" stream that rolls over at midnight and on time/time-zone changes. */
    @NonNull
    public TodayLiveData today() {
        return today;
    }
}
