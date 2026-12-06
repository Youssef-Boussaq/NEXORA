package com.nexora.app.core.notification;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.nexora.app.core.work.RescheduleRemindersWorker;

/** Alarms are lost on reboot and app update, so both trigger a background job that restores them. */
public final class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                    RescheduleRemindersWorker.UNIQUE_NAME,
                    ExistingWorkPolicy.REPLACE,
                    new OneTimeWorkRequest.Builder(RescheduleRemindersWorker.class).build());
        }
    }
}
