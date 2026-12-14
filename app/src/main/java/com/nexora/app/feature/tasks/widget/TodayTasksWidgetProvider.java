package com.nexora.app.feature.tasks.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.format.DateUtils;
import android.widget.RemoteViews;

import androidx.annotation.NonNull;

import com.nexora.app.MainActivity;
import com.nexora.app.R;
import com.nexora.app.NexoraApp;
import com.nexora.app.di.AppContainer;

/**
 * The home-screen widget: today's open tasks (and overdue ones) with a check box that completes them.
 * While the app lock is on it shows only a locked message, so the home screen never reveals task titles.
 */
public class TodayTasksWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(@NonNull Context context, @NonNull AppWidgetManager manager, @NonNull int[] widgetIds) {
        for (int id : widgetIds) {
            manager.updateAppWidget(id, build(context, id));
        }
    }

    @Override
    public void onReceive(@NonNull Context context, @NonNull Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (Intent.ACTION_DATE_CHANGED.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            refreshAll(context); // "today" moved on
        }
    }

    /** Rebuilds every widget on the home screen, if there are any. */
    public static void refreshAll(@NonNull Context context) {
        Context app = context.getApplicationContext();
        AppWidgetManager manager = AppWidgetManager.getInstance(app);
        int[] ids = manager.getAppWidgetIds(new ComponentName(app, TodayTasksWidgetProvider.class));
        if (ids.length == 0) {
            return;
        }
        for (int id : ids) {
            manager.updateAppWidget(id, build(app, id));
        }
        manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list);
    }

    /** Refreshes the widget whenever the tasks or the app lock change, for as long as the app process lives. */
    public static void keepUpToDate(@NonNull Context context, @NonNull AppContainer container) {
        Context app = context.getApplicationContext();
        container.taskRepository().observeTasks().observeForever(tasks -> refreshAll(app));
        container.appLock().getState().observeForever(state -> refreshAll(app));
    }

    @NonNull
    static RemoteViews build(@NonNull Context context, int widgetId) {
        AppContainer container = NexoraApp.container(context);
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_today);
        views.setTextViewText(R.id.widget_date, DateUtils.formatDateTime(context, container.clock().nowMillis(),
                DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_ALL));

        PendingIntent openApp = PendingIntent.getActivity(context, 0, new Intent(context, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_header, openApp);

        if (container.appLock().isEnabled()) {
            views.setViewVisibility(R.id.widget_list, android.view.View.GONE);
            views.setViewVisibility(R.id.widget_empty, android.view.View.GONE);
            views.setViewVisibility(R.id.widget_locked, android.view.View.VISIBLE);
            views.setOnClickPendingIntent(R.id.widget_locked, openApp);
            return views;
        }
        views.setViewVisibility(R.id.widget_locked, android.view.View.GONE);
        views.setViewVisibility(R.id.widget_list, android.view.View.VISIBLE);

        Intent service = new Intent(context, TodayTasksWidgetService.class)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        service.setData(Uri.parse(service.toUri(Intent.URI_INTENT_SCHEME))); // one adapter per widget
        views.setRemoteAdapter(R.id.widget_list, service);
        views.setEmptyView(R.id.widget_list, R.id.widget_empty);

        // The check boxes send this to the receiver below. It is not exported, so no other app can use it.
        PendingIntent complete = PendingIntent.getBroadcast(context, 0,
                new Intent(context, TaskWidgetActionReceiver.class).setAction(TaskWidgetActionReceiver.ACTION_COMPLETE),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        views.setPendingIntentTemplate(R.id.widget_list, complete);
        return views;
    }
}
