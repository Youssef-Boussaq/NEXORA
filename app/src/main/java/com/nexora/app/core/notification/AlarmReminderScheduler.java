package com.nexora.app.core.notification;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.annotation.NonNull;

/**
 * {@link ReminderScheduler} backed by AlarmManager. Uses an exact alarm when the app is allowed to,
 * and otherwise a ten-minute window, so a reminder is never silently dropped.
 */
public final class AlarmReminderScheduler implements ReminderScheduler {

    /** Width of the fallback window when exact alarms are not allowed. */
    private static final long FALLBACK_WINDOW_MILLIS = 10 * 60_000L;

    private final Context context;
    private final AlarmManager alarms;

    public AlarmReminderScheduler(@NonNull Context context) {
        this.context = context.getApplicationContext();
        this.alarms = this.context.getSystemService(AlarmManager.class);
    }

    @Override
    public void schedule(long taskId, long triggerAtMillis) {
        if (alarms == null) {
            return;
        }
        PendingIntent intent = pendingIntent(taskId, PendingIntent.FLAG_UPDATE_CURRENT);
        if (intent == null) {
            return;
        }
        if (ReminderPermissions.canScheduleExactAlarms(context)) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, intent);
                return;
            } catch (SecurityException revoked) {
                // Permission was revoked between the check and the call: fall through to the window.
            }
        }
        alarms.setWindow(AlarmManager.RTC_WAKEUP, triggerAtMillis, FALLBACK_WINDOW_MILLIS, intent);
    }

    @Override
    public void cancel(long taskId) {
        if (alarms == null) {
            return;
        }
        PendingIntent existing = pendingIntent(taskId, PendingIntent.FLAG_NO_CREATE);
        if (existing != null) {
            alarms.cancel(existing);
            existing.cancel();
        }
    }

    private PendingIntent pendingIntent(long taskId, int flag) {
        Intent intent = new Intent(context, TaskReminderReceiver.class)
                .setAction(TaskReminderReceiver.ACTION_TASK_REMINDER)
                .setData(Uri.parse("nexora://task/" + taskId))
                .putExtra(TaskReminderReceiver.EXTRA_TASK_ID, taskId);
        return PendingIntent.getBroadcast(context, (int) taskId, intent, flag | PendingIntent.FLAG_IMMUTABLE);
    }
}
