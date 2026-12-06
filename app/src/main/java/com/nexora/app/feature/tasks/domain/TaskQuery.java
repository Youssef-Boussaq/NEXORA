package com.nexora.app.feature.tasks.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/** What the user currently asks the planner to show: a tab plus optional filters and a sort order. */
public final class TaskQuery {

    /** Category id meaning "any category". */
    public static final long ANY_CATEGORY = 0L;

    @NonNull public final TaskTab tab;
    public final long categoryId;
    @Nullable public final TaskStatus status;
    @NonNull public final TaskSort sort;

    public TaskQuery(@NonNull TaskTab tab, long categoryId, @Nullable TaskStatus status, @NonNull TaskSort sort) {
        this.tab = tab;
        this.categoryId = categoryId;
        this.status = status;
        this.sort = sort;
    }

    @NonNull
    public static TaskQuery initial() {
        return new TaskQuery(TaskTab.TODAY, ANY_CATEGORY, null, TaskSort.DEADLINE);
    }

    @NonNull
    public TaskQuery withTab(@NonNull TaskTab newTab) {
        return new TaskQuery(newTab, categoryId, status, sort);
    }

    @NonNull
    public TaskQuery withCategory(long newCategoryId) {
        return new TaskQuery(tab, newCategoryId, status, sort);
    }

    @NonNull
    public TaskQuery withStatus(@Nullable TaskStatus newStatus) {
        return new TaskQuery(tab, categoryId, newStatus, sort);
    }

    @NonNull
    public TaskQuery withSort(@NonNull TaskSort newSort) {
        return new TaskQuery(tab, categoryId, status, newSort);
    }

    /** True when a category or status filter narrows the list (the tab and sort order do not count). */
    public boolean hasActiveFilters() {
        return categoryId != ANY_CATEGORY || status != null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TaskQuery)) return false;
        TaskQuery q = (TaskQuery) o;
        return tab == q.tab && categoryId == q.categoryId && status == q.status && sort == q.sort;
    }

    @Override
    public int hashCode() {
        return Objects.hash(tab, categoryId, status, sort);
    }
}
