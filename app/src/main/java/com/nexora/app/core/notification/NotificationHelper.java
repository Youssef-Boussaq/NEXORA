package com.nexora.app.core.notification;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.nexora.app.MainActivity;
import com.nexora.app.R;
import com.nexora.app.feature.tasks.data.TaskEntity;

/** Builds and shows notifications. */
public final class NotificationHelper {

    /** Habit notification ids start here so they never clash with task (small) and budget (1 000 000) ids. */
    private static final int HABIT_NOTIFICATION_OFFSET = 2_000_000;

    private NotificationHelper() {
    }

    /** Shows the reminder for a habit; tapping it opens the habit. Does nothing if notifications are off. */
    @SuppressLint("MissingPermission") // guarded by areNotificationsEnabled()
    public static void showHabitReminder(@NonNull Context context,
                                         @NonNull com.nexora.app.feature.habits.data.HabitEntity habit) {
        NotificationManagerCompat manager = NotificationManagerCompat.from(context);
        if (!manager.areNotificationsEnabled()) {
            return;
        }
        int id = (int) habit.id + HABIT_NOTIFICATION_OFFSET;
        Intent open = new Intent(context, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_HABIT_ID, habit.id);
        PendingIntent contentIntent = PendingIntent.getActivity(
                context, id, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, NotificationChannels.HABIT_REMINDERS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(habit.name)
                .setContentText(context.getString(R.string.notification_habit_reminder_text))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(contentIntent);
        manager.notify(id, builder.build());
    }

    /** Shows the reminder for a task; tapping it opens the task editor. Does nothing if notifications are off. */
    @SuppressLint("MissingPermission") // guarded by areNotificationsEnabled()
    public static void showTaskReminder(@NonNull Context context, @NonNull TaskEntity task) {
        NotificationManagerCompat manager = NotificationManagerCompat.from(context);
        if (!manager.areNotificationsEnabled()) {
            return;
        }
        Intent open = new Intent(context, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_TASK_ID, task.id);
        PendingIntent contentIntent = PendingIntent.getActivity(
                context, (int) task.id, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, NotificationChannels.TASK_REMINDERS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(task.title)
                .setContentText(context.getString(R.string.notification_task_reminder_text))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentIntent);
        manager.notify((int) task.id, builder.build());
    }
}
