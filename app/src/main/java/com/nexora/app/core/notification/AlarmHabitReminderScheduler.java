package com.nexora.app.core.notification;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.annotation.NonNull;

/**
 * {@link HabitReminderScheduler} backed by AlarmManager, with the same rules as task reminders: an exact alarm
 * when allowed, otherwise a ten-minute window.
 */
public final class AlarmHabitReminderScheduler implements HabitReminderScheduler {

    private static final long FALLBACK_WINDOW_MILLIS = 10 * 60_000L;

    private final Context context;
    private final AlarmManager alarms;

    public AlarmHabitReminderScheduler(@NonNull Context context) {
        this.context = context.getApplicationContext();
        this.alarms = this.context.getSystemService(AlarmManager.class);
    }

    @Override
    public void schedule(long habitId, long triggerAtMillis) {
        if (alarms == null) {
            return;
        }
        PendingIntent intent = pendingIntent(habitId, PendingIntent.FLAG_UPDATE_CURRENT);
        if (intent == null) {
            return;
        }
        if (ReminderPermissions.canScheduleExactAlarms(context)) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, intent);
                return;
            } catch (SecurityException revoked) {
                // fall through to the window
            }
        }
        alarms.setWindow(AlarmManager.RTC_WAKEUP, triggerAtMillis, FALLBACK_WINDOW_MILLIS, intent);
    }

    @Override
    public void cancel(long habitId) {
        if (alarms == null) {
            return;
        }
        PendingIntent existing = pendingIntent(habitId, PendingIntent.FLAG_NO_CREATE);
        if (existing != null) {
            alarms.cancel(existing);
            existing.cancel();
        }
    }

    private PendingIntent pendingIntent(long habitId, int flag) {
        Intent intent = new Intent(context, HabitReminderReceiver.class)
                .setAction(HabitReminderReceiver.ACTION_HABIT_REMINDER)
                .setData(Uri.parse("nexora://habit/" + habitId))
                .putExtra(HabitReminderReceiver.EXTRA_HABIT_ID, habitId);
        // Offset the request code so a habit and a task with the same id never share an alarm.
        return PendingIntent.getBroadcast(context, (int) habitId + 1_000_000, intent, flag | PendingIntent.FLAG_IMMUTABLE);
    }
}
