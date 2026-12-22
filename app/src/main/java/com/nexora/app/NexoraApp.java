package com.nexora.app;

import android.app.Application;
import android.content.Context;

import androidx.annotation.NonNull;

import com.nexora.app.core.notification.NotificationChannels;
import com.nexora.app.core.work.RecurringWorker;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.habits.widget.TodayHabitsWidgetProvider;
import com.nexora.app.feature.tasks.widget.TodayTasksWidgetProvider;

public class NexoraApp extends Application {

    private AppContainer container;

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationChannels.create(this);
        container = new AppContainer(this);
        container.themeStore().applySaved(); // before the first activity, so there is no theme flash
        TodayTasksWidgetProvider.keepUpToDate(this, container);
        TodayHabitsWidgetProvider.keepUpToDate(this, container);
        RecurringWorker.schedule(this);
    }

    @NonNull
    public AppContainer getContainer() {
        return container;
    }

    /** Convenience accessor from any Context (Activity, Fragment#requireContext, Worker, Receiver). */
    @NonNull
    public static AppContainer container(@NonNull Context context) {
        return ((NexoraApp) context.getApplicationContext()).getContainer();
    }
}
