package com.nexora.app.core.work;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.nexora.app.NexoraApp;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.tasks.data.TaskEntity;

import java.util.List;

/** Re-creates the alarms of every open task whose reminder is still in the future. */
public final class RescheduleRemindersWorker extends Worker {

    public static final String UNIQUE_NAME = "reschedule_reminders";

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
        return Result.success();
    }
}
