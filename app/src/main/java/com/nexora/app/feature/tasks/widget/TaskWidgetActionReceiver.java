package com.nexora.app.feature.tasks.widget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;

import com.nexora.app.NexoraApp;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.tasks.domain.TaskStatus;

/** Completes the task whose check box was tapped in the widget. Ignored while the app lock is on. */
public final class TaskWidgetActionReceiver extends BroadcastReceiver {

    public static final String ACTION_COMPLETE = "com.nexora.app.action.WIDGET_COMPLETE_TASK";
    public static final String EXTRA_TASK_ID = "com.nexora.app.extra.WIDGET_TASK_ID";

    @Override
    public void onReceive(@NonNull Context context, @NonNull Intent intent) {
        if (!ACTION_COMPLETE.equals(intent.getAction())) {
            return;
        }
        long taskId = intent.getLongExtra(EXTRA_TASK_ID, 0L);
        AppContainer container = NexoraApp.container(context);
        if (taskId == 0L || container.appLock().isEnabled()) {
            return; // the widget shows no tasks while locked, so nothing legitimate can arrive
        }
        PendingResult pending = goAsync(); // null when not delivered by the system (tests)
        container.taskRepository().setStatus(taskId, TaskStatus.COMPLETED, result -> {
            TodayTasksWidgetProvider.refreshAll(context);
            if (pending != null) pending.finish();
        });
    }
}
