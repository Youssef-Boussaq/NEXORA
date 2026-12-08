package com.nexora.app.core.notification;

import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;


import com.nexora.app.core.work.RescheduleRemindersWorker;

/**
 * Alarms are lost on reboot and app update, and become exact again when the user grants exact alarms;
 * each of these triggers a background job that restores them.
 */
public final class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                || AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED.equals(action)) {
            RescheduleRemindersWorker.enqueue(context);
        }
    }
}
