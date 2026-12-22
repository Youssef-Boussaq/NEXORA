package com.nexora.app.core.work;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.nexora.app.NexoraApp;
import com.nexora.app.di.AppContainer;

import java.util.concurrent.TimeUnit;

/** Adds the repeating transactions that are due and sends "bill due soon" reminders. Runs at start and twice a day. */
public final class RecurringWorker extends Worker {

    public static final String PERIODIC_NAME = "recurring_transactions_periodic";
    public static final String NOW_NAME = "recurring_transactions_now";

    public RecurringWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    /** Called once per app start: a run now (catch up) and the twice-daily schedule. */
    public static void schedule(@NonNull Context context) {
        WorkManager manager = WorkManager.getInstance(context);
        manager.enqueueUniqueWork(NOW_NAME, ExistingWorkPolicy.REPLACE,
                new OneTimeWorkRequest.Builder(RecurringWorker.class).build());
        manager.enqueueUniquePeriodicWork(PERIODIC_NAME, ExistingPeriodicWorkPolicy.KEEP,
                new PeriodicWorkRequest.Builder(RecurringWorker.class, 12, TimeUnit.HOURS).build());
    }

    @NonNull
    @Override
    public Result doWork() {
        AppContainer container = NexoraApp.container(getApplicationContext());
        container.financePlusRepository().processDueBlocking(container.clock().today());
        return Result.success();
    }
}
