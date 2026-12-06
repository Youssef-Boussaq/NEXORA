package com.nexora.app.core.notification;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.nexora.app.NexoraApp;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.tasks.data.TaskEntity;

/** Fires when a task reminder alarm goes off and shows the notification. */
public final class TaskReminderReceiver extends BroadcastReceiver {

    public static final String ACTION_TASK_REMINDER = "com.nexora.app.action.TASK_REMINDER";
    public static final String EXTRA_TASK_ID = "com.nexora.app.extra.TASK_ID";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!ACTION_TASK_REMINDER.equals(intent.getAction())) {
            return;
        }
        long taskId = intent.getLongExtra(EXTRA_TASK_ID, 0L);
        if (taskId == 0L) {
            return;
        }
        AppContainer container = NexoraApp.container(context);
        PendingResult pending = goAsync();
        container.executors().diskIO().execute(() -> {
            try {
                // Re-read the task: it may have been completed, cancelled or deleted since scheduling.
                TaskEntity task = container.taskRepository().getTaskBlocking(taskId);
                if (task != null && task.status.isOpen()) {
                    NotificationHelper.showTaskReminder(context, task);
                }
            } finally {
                pending.finish();
            }
        });
    }
}
