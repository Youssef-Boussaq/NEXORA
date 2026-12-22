package com.nexora.app.core.notification;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;

import androidx.annotation.NonNull;

import com.nexora.app.R;

/** Creates the notification channels. Safe to call on every app start. */
public final class NotificationChannels {

    public static final String TASK_REMINDERS = "task_reminders";
    public static final String BUDGET_ALERTS = "budget_alerts";
    public static final String HABIT_REMINDERS = "habit_reminders";
    public static final String BILL_REMINDERS = "bill_reminders";

    private NotificationChannels() {
    }

    public static void create(@NonNull Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }
        NotificationChannel taskReminders = new NotificationChannel(
                TASK_REMINDERS,
                context.getString(R.string.channel_task_reminders_name),
                NotificationManager.IMPORTANCE_HIGH);
        taskReminders.setDescription(context.getString(R.string.channel_task_reminders_description));
        manager.createNotificationChannel(taskReminders);

        NotificationChannel budgetAlerts = new NotificationChannel(
                BUDGET_ALERTS,
                context.getString(R.string.channel_budget_alerts_name),
                NotificationManager.IMPORTANCE_DEFAULT);
        budgetAlerts.setDescription(context.getString(R.string.channel_budget_alerts_description));
        manager.createNotificationChannel(budgetAlerts);

        NotificationChannel habitReminders = new NotificationChannel(
                HABIT_REMINDERS,
                context.getString(R.string.channel_habit_reminders_name),
                NotificationManager.IMPORTANCE_DEFAULT);
        habitReminders.setDescription(context.getString(R.string.channel_habit_reminders_description));
        manager.createNotificationChannel(habitReminders);

        NotificationChannel billReminders = new NotificationChannel(
                BILL_REMINDERS,
                context.getString(R.string.channel_bill_reminders_name),
                NotificationManager.IMPORTANCE_DEFAULT);
        billReminders.setDescription(context.getString(R.string.channel_bill_reminders_description));
        manager.createNotificationChannel(billReminders);
    }
}
