package com.nexora.app.feature.security.data;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationManagerCompat;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.database.NexoraDatabase;
import com.nexora.app.core.notification.ReminderScheduler;
import com.nexora.app.core.ui.ThemeStore;
import com.nexora.app.feature.finance.data.AccountSeed;
import com.nexora.app.feature.finance.data.FinanceCategorySeed;
import com.nexora.app.feature.security.domain.AppLock;
import com.nexora.app.feature.tasks.data.TaskCategorySeed;
import com.nexora.app.feature.tasks.data.TaskEntity;

import java.util.List;

/** Erases the database, pending reminders, notifications, the PIN and the theme choice. */
public final class DefaultDataEraser implements DataEraser {

    private final Context context;
    private final NexoraDatabase database;
    private final ReminderScheduler reminders;
    private final AppExecutors executors;
    private final ThemeStore themeStore;
    private final AppLock appLock;

    public DefaultDataEraser(@NonNull Context context, @NonNull NexoraDatabase database,
                             @NonNull ReminderScheduler reminders, @NonNull AppExecutors executors,
                             @NonNull ThemeStore themeStore, @NonNull AppLock appLock) {
        this.context = context.getApplicationContext();
        this.database = database;
        this.reminders = reminders;
        this.executors = executors;
        this.themeStore = themeStore;
        this.appLock = appLock;
    }

    @Override
    public void eraseEverything(@NonNull ResultCallback<Void> callback) {
        executors.diskIO().execute(() -> {
            Result<Void> result;
            try {
                List<TaskEntity> withReminders = database.taskDao().getFutureReminders(0L);
                for (TaskEntity task : withReminders) {
                    reminders.cancel(task.id);
                }
                database.clearAllTables();
                SupportSQLiteDatabase db = database.getOpenHelper().getWritableDatabase();
                TaskCategorySeed.insertDefaults(db); // like a fresh install, the default categories exist
                FinanceCategorySeed.insertDefaults(db);
                AccountSeed.insertDefault(db);
                result = Result.success(null);
            } catch (RuntimeException e) {
                result = Result.failure(e);
            }
            Result<Void> done = result;
            executors.mainThread().execute(() -> {
                if (done.isSuccess()) {
                    NotificationManagerCompat.from(context).cancelAll();
                    themeStore.apply("SYSTEM");
                    appLock.resetAfterErase();
                }
                callback.onResult(done);
            });
        });
    }
}
