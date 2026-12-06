package com.nexora.app.di;

import android.content.Context;

import androidx.annotation.NonNull;

import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.database.NexoraDatabase;
import com.nexora.app.core.notification.AlarmReminderScheduler;
import com.nexora.app.core.notification.ReminderScheduler;
import com.nexora.app.core.time.Clock;
import com.nexora.app.core.time.DeviceClock;
import com.nexora.app.core.time.TodayLiveData;
import com.nexora.app.feature.tasks.data.DefaultTaskRepository;
import com.nexora.app.feature.tasks.data.TaskRepository;

/**
 * Manual dependency container, created once in {@link com.nexora.app.NexoraApp}.
 * Repositories are added here as each feature is built; ViewModel factories read from it.
 */
public final class AppContainer {

    private final Clock clock;
    private final AppExecutors executors;
    private final NexoraDatabase database;
    private final TodayLiveData today;
    private final ReminderScheduler reminderScheduler;
    private final TaskRepository taskRepository;

    public AppContainer(@NonNull Context context) {
        Context app = context.getApplicationContext();
        this.clock = new DeviceClock();
        this.executors = new AppExecutors();
        this.database = NexoraDatabase.create(app);
        this.today = new TodayLiveData(app, clock);
        this.reminderScheduler = new AlarmReminderScheduler(app);
        this.taskRepository = new DefaultTaskRepository(
                database.taskDao(), database.taskCategoryDao(), executors, clock, reminderScheduler);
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

    @NonNull
    public ReminderScheduler reminderScheduler() {
        return reminderScheduler;
    }

    @NonNull
    public TaskRepository taskRepository() {
        return taskRepository;
    }
}
