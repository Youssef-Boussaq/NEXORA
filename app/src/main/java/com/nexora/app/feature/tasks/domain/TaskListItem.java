package com.nexora.app.feature.tasks.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.feature.tasks.data.TaskEntity;

import java.util.Objects;

/** One row of the planner list: a date header, a priority header or a task. */
public final class TaskListItem {

    public enum Type { DATE_HEADER, PRIORITY_HEADER, TASK }

    @NonNull public final Type type;
    /** Epoch day of a DATE_HEADER, or null for the "no date" group. */
    @Nullable public final Integer day;
    @Nullable public final TaskPriority priority;
    @Nullable public final TaskEntity task;

    private TaskListItem(@NonNull Type type, @Nullable Integer day, @Nullable TaskPriority priority,
                         @Nullable TaskEntity task) {
        this.type = type;
        this.day = day;
        this.priority = priority;
        this.task = task;
    }

    @NonNull
    public static TaskListItem dateHeader(@Nullable Integer epochDay) {
        return new TaskListItem(Type.DATE_HEADER, epochDay, null, null);
    }

    @NonNull
    public static TaskListItem priorityHeader(@NonNull TaskPriority priority) {
        return new TaskListItem(Type.PRIORITY_HEADER, null, priority, null);
    }

    @NonNull
    public static TaskListItem task(@NonNull TaskEntity task) {
        return new TaskListItem(Type.TASK, null, null, task);
    }

    /** Stable identity for list diffing. */
    @NonNull
    public String key() {
        switch (type) {
            case DATE_HEADER:
                return "d:" + day;
            case PRIORITY_HEADER:
                return "p:" + priority;
            default:
                return "t:" + Objects.requireNonNull(task).id;
        }
    }

    public boolean sameContent(@NonNull TaskListItem other) {
        if (type != other.type) return false;
        if (type == Type.TASK) {
            return Objects.requireNonNull(task).sameContent(Objects.requireNonNull(other.task));
        }
        return Objects.equals(day, other.day) && priority == other.priority;
    }
}
