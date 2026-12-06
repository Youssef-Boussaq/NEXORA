package com.nexora.app.core.notification;

import android.Manifest;
import android.app.AlarmManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

/** Runtime checks for what reminders need: the notification permission and (API 31+) exact alarms. */
public final class ReminderPermissions {

    private ReminderPermissions() {
    }

    /** True when notifications can be shown (the POST_NOTIFICATIONS runtime permission exists from API 33). */
    public static boolean canPostNotifications(@NonNull Context context) {
        if (Build.VERSION.SDK_INT >= 33) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    /** True when reminders can fire at the exact minute rather than within a short window. */
    public static boolean canScheduleExactAlarms(@NonNull Context context) {
        if (Build.VERSION.SDK_INT >= 31) {
            AlarmManager alarms = context.getSystemService(AlarmManager.class);
            return alarms != null && alarms.canScheduleExactAlarms();
        }
        return true;
    }
}
