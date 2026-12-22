package com.nexora.app.feature.habits.widget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;

import com.nexora.app.NexoraApp;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.habits.domain.HabitRules;

/** Adds one to the habit whose check box was tapped in the widget. Ignored while the app lock is on. */
public final class HabitWidgetActionReceiver extends BroadcastReceiver {

    public static final String ACTION_ADD = "com.nexora.app.action.WIDGET_ADD_HABIT_PROGRESS";
    public static final String EXTRA_HABIT_ID = "com.nexora.app.extra.WIDGET_HABIT_ID";

    @Override
    public void onReceive(@NonNull Context context, @NonNull Intent intent) {
        if (!ACTION_ADD.equals(intent.getAction())) {
            return;
        }
        long habitId = intent.getLongExtra(EXTRA_HABIT_ID, 0L);
        AppContainer container = NexoraApp.container(context);
        if (habitId == 0L || container.appLock().isEnabled()) {
            return;
        }
        PendingResult pending = goAsync(); // null when not delivered by the system (tests)
        container.executors().diskIO().execute(() -> {
            HabitEntity habit = container.habitRepository().getHabitBlocking(habitId);
            int day = (int) container.clock().today().toEpochDay();
            if (habit == null || !HabitRules.canRecord(habit, day, container.clock().today())) {
                finish(context, pending);
                return;
            }
            int count = container.habitRepository().getCompletionCountBlocking(habitId, day);
            if (HabitRules.isDone(habit, count)) {
                finish(context, pending); // a tap on the widget only adds; undoing is done in the app
                return;
            }
            container.habitRepository().setCompletionCount(habitId, day, count + 1, result -> finish(context, pending));
        });
    }

    private static void finish(Context context, PendingResult pending) {
        TodayHabitsWidgetProvider.refreshAll(context);
        if (pending != null) pending.finish();
    }
}
