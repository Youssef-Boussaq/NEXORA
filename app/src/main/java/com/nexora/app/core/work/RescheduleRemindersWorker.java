package com.nexora.app.core.work;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.nexora.app.NexoraApp;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.habits.domain.HabitReminderPlanner;
import com.nexora.app.feature.tasks.data.TaskEntity;

import java.util.List;

/** Re-creates the alarms of every open task whose reminder is still in the future. */
public final class RescheduleRemindersWorker extends Worker {

    public static final String UNIQUE_NAME = "reschedule_reminders";

    /** Queues one run. Safe to call often: a newer request replaces one that has not finished. */
    public static void enqueue(@NonNull Context context) {
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.REPLACE,
                new OneTimeWorkRequest.Builder(RescheduleRemindersWorker.class).build());
    }

    public RescheduleRemindersWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        AppContainer container = NexoraApp.container(getApplicationContext());
        List<TaskEntity> tasks = container.taskRepository()
                .getFutureRemindersBlocking(container.clock().nowMillis());
        for (TaskEntity task : tasks) {
            if (task.reminderAt != null) {
                container.reminderScheduler().schedule(task.id, task.reminderAt);
            }
        }
        // Habit reminders are a chain (each one schedules the next), so after a restart or a restore the
        // chain is started again from the next due moment.
        for (HabitEntity habit : container.habitRepository().getActiveWithReminderBlocking()) {
            Long at = HabitReminderPlanner.nextReminderAt(habit, container.clock().nowMillis(), container.clock().zone());
            if (at != null) {
                container.habitReminderScheduler().schedule(habit.id, at);
            }
        }
        return Result.success();
    }
}
