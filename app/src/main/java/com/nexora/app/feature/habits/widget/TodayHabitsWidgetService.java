package com.nexora.app.feature.habits.widget;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import androidx.annotation.NonNull;

import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.core.time.DateFormats;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.habits.domain.HabitListBuilder;
import com.nexora.app.feature.habits.domain.HabitListItem;
import com.nexora.app.feature.habits.domain.HabitRowModel;
import com.nexora.app.feature.habits.domain.HabitRules;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Supplies the rows of the habits widget: habits due today that are not done yet. */
public class TodayHabitsWidgetService extends RemoteViewsService {

    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext());
    }

    static final class Factory implements RemoteViewsService.RemoteViewsFactory {

        private final Context context;
        private List<HabitRowModel> rows = new ArrayList<>();

        Factory(@NonNull Context context) {
            this.context = context;
        }

        @Override
        public void onCreate() {
        }

        @Override
        public void onDataSetChanged() {
            AppContainer container = NexoraApp.container(context);
            List<HabitRowModel> open = new ArrayList<>();
            if (!container.appLock().isEnabled()) {
                LocalDate today = container.clock().today();
                for (HabitListItem item : HabitListBuilder.build(container.habitRepository().getAllHabitsBlocking(),
                        container.habitRepository().getAllCompletionsBlocking(), today, false)) {
                    HabitRowModel row = item.row;
                    if (row != null && row.scheduledToday && !HabitRules.isDone(row.habit, row.todayCount)) {
                        open.add(row);
                    }
                }
            }
            rows = open;
        }

        @Override
        public void onDestroy() {
            rows = new ArrayList<>();
        }

        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public RemoteViews getViewAt(int position) {
            RemoteViews view = new RemoteViews(context.getPackageName(), R.layout.widget_item);
            if (position < 0 || position >= rows.size()) {
                return view;
            }
            HabitRowModel row = rows.get(position);
            view.setTextViewText(R.id.widget_item_title, row.habit.name);
            view.setTextViewText(R.id.widget_item_detail, detail(row));
            view.setContentDescription(R.id.widget_item_check, context.getString(R.string.habit_check_complete, row.habit.name));
            view.setOnClickFillInIntent(R.id.widget_item_check,
                    new Intent().putExtra(HabitWidgetActionReceiver.EXTRA_HABIT_ID, row.habit.id));
            return view;
        }

        /** "2 of 8 glasses" for a counted habit, otherwise the reminder time when there is one. */
        private String detail(HabitRowModel row) {
            if (row.habit.targetCount > 1) {
                String progress = context.getString(R.string.habits_widget_progress, row.todayCount, row.habit.targetCount);
                return row.habit.targetUnit.isEmpty() ? progress : progress + " " + row.habit.targetUnit;
            }
            if (row.habit.reminderTime != null) {
                return DateFormats.time(context, row.habit.reminderTime);
            }
            return "";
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
            return position < rows.size() ? rows.get(position).habit.id : position;
        }

        @Override
        public boolean hasStableIds() {
            return true;
        }
    }
}
