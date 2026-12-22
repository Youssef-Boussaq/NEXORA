package com.nexora.app.core.notification;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;

import com.nexora.app.NexoraApp;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.habits.domain.HabitReminderPlanner;

/**
 * Fires when a habit reminder alarm goes off. It shows the notification only if the habit is still due and not
 * yet done today, then schedules the next one: reminders are a chain, one alarm at a time.
 */
public final class HabitReminderReceiver extends BroadcastReceiver {

    public static final String ACTION_HABIT_REMINDER = "com.nexora.app.action.HABIT_REMINDER";
    public static final String EXTRA_HABIT_ID = "com.nexora.app.extra.HABIT_ID";

    @Override
    public void onReceive(@NonNull Context context, @NonNull Intent intent) {
        if (!ACTION_HABIT_REMINDER.equals(intent.getAction())) {
            return;
        }
        long habitId = intent.getLongExtra(EXTRA_HABIT_ID, 0L);
        if (habitId == 0L) {
            return;
        }
        AppContainer container = NexoraApp.container(context);
        PendingResult pending = goAsync(); // null when not delivered by the system (tests)
        container.executors().diskIO().execute(() -> {
            try {
                HabitEntity habit = container.habitRepository().getHabitBlocking(habitId);
                if (habit == null || habit.isArchived || habit.reminderTime == null) {
                    return; // deleted, archived or switched off since the alarm was set: the chain ends here
                }
                long now = container.clock().nowMillis();
                int today = (int) container.clock().today().toEpochDay();
                int done = container.habitRepository().getCompletionCountBlocking(habitId, today);
                if (HabitReminderPlanner.shouldNotify(habit, container.clock().today(), done)) {
                    NotificationHelper.showHabitReminder(context, habit);
                }
                // A minute of margin: an alarm that fires a moment early must not schedule itself again.
                Long next = HabitReminderPlanner.nextReminderAt(habit, now + 60_000L, container.clock().zone());
                if (next != null) {
                    container.habitReminderScheduler().schedule(habitId, next);
                }
            } finally {
                if (pending != null) pending.finish();
            }
        });
    }
}
