package com.nexora.app.feature.tasks.widget;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import androidx.annotation.NonNull;

import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.ui.TaskUi;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Supplies the rows of the widget's list. */
public class TodayTasksWidgetService extends RemoteViewsService {

    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext());
    }

    /** Reads on the system's binder thread, which is allowed here (and keeps the database off the main thread). */
    static final class Factory implements RemoteViewsService.RemoteViewsFactory {

        private final Context context;
        private List<TaskEntity> tasks = new ArrayList<>();
        private LocalDate today = LocalDate.MIN;

        Factory(@NonNull Context context) {
            this.context = context;
        }

        @Override
        public void onCreate() {
        }

        @Override
        public void onDataSetChanged() {
            AppContainer container = NexoraApp.container(context);
            today = container.clock().today();
            tasks = container.appLock().isEnabled()
                    ? new ArrayList<>()
                    : container.taskRepository().getOpenTasksDueUpToBlocking((int) today.toEpochDay());
        }

        @Override
        public void onDestroy() {
            tasks = new ArrayList<>();
        }

        @Override
        public int getCount() {
            return tasks.size();
        }

        @Override
        public RemoteViews getViewAt(int position) {
            RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.widget_item);
            if (position < 0 || position >= tasks.size()) {
                return row;
            }
            TaskEntity task = tasks.get(position);
            row.setTextViewText(R.id.widget_item_title, task.title);
            row.setTextViewText(R.id.widget_item_detail, detail(task));
            row.setContentDescription(R.id.widget_item_check, context.getString(R.string.task_check_description, task.title));
            row.setOnClickFillInIntent(R.id.widget_item_check,
                    new Intent().putExtra(TaskWidgetActionReceiver.EXTRA_TASK_ID, task.id));
            return row;
        }

        /** "Overdue", the start time, or nothing. */
        private String detail(TaskEntity task) {
            if (task.dueDate != null && task.dueDate < today.toEpochDay()) {
                return context.getString(R.string.task_overdue);
            }
            if (task.startTime != null) {
                return com.nexora.app.core.time.DateFormats.time(context, task.startTime);
            }
            return context.getString(TaskUi.priorityLabel(task.priority));
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 1;
        }

        @Override
        public long getItemId(int position) {
            return position < tasks.size() ? tasks.get(position).id : position;
        }

        @Override
        public boolean hasStableIds() {
            return true;
        }
    }
}
