package com.nexora.app.feature.tasks.ui;

import androidx.annotation.NonNull;

import com.nexora.app.feature.tasks.data.TaskCategoryEntity;
import com.nexora.app.feature.tasks.domain.TaskListItem;
import com.nexora.app.feature.tasks.domain.TaskQuery;

import java.time.LocalDate;
import java.util.List;

/** Everything the planner screen needs to render. Immutable. */
public final class TasksUiState {

    @NonNull public final List<TaskListItem> items;
    @NonNull public final TaskQuery query;
    @NonNull public final List<TaskCategoryEntity> categories;
    @NonNull public final LocalDate today;
    /** False when no task exists at all (shows the "first task" empty state instead of "nothing here"). */
    public final boolean hasAnyTasks;

    public TasksUiState(@NonNull List<TaskListItem> items, @NonNull TaskQuery query,
                        @NonNull List<TaskCategoryEntity> categories, @NonNull LocalDate today,
                        boolean hasAnyTasks) {
        this.items = items;
        this.query = query;
        this.categories = categories;
        this.today = today;
        this.hasAnyTasks = hasAnyTasks;
    }
}
