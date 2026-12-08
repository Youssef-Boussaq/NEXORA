package com.nexora.app.feature.tasks.ui;

import androidx.annotation.NonNull;

import com.nexora.app.feature.tasks.data.TaskCategoryEntity;
import com.nexora.app.feature.tasks.domain.TaskListItem;
import com.nexora.app.feature.tasks.domain.TaskQuery;

import java.time.LocalDate;
import java.util.List;
import com.nexora.app.feature.tasks.domain.WeekDays;

/** Everything the planner screen needs to render. Immutable. */
public final class TasksUiState {

    @NonNull public final List<TaskListItem> items;
    @NonNull public final TaskQuery query;
    @NonNull public final List<TaskCategoryEntity> categories;
    @NonNull public final LocalDate today;
    /** False when no task exists at all (shows the "first task" empty state instead of "nothing here"). */
    public final boolean hasAnyTasks;
    /** The week strip's seven days. */
    @NonNull public final List<WeekDays.Day> week;

    public TasksUiState(@NonNull List<TaskListItem> items, @NonNull TaskQuery query,
                        @NonNull List<TaskCategoryEntity> categories, @NonNull LocalDate today,
                        boolean hasAnyTasks, @NonNull List<WeekDays.Day> week) {
        this.week = week;
        this.items = items;
        this.query = query;
        this.categories = categories;
        this.today = today;
        this.hasAnyTasks = hasAnyTasks;
    }
}
