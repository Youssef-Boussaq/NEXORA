package com.nexora.app.feature.tasks.domain;

import androidx.annotation.NonNull;

import com.nexora.app.feature.tasks.data.TaskEntity;

import java.time.LocalDate;

/** Pure task rules shared by the Tasks screens, statistics and the Dashboard. */
public final class TaskRules {

    private TaskRules() {
    }

    /** A task is overdue when it is still open and its due date is before today. */
    public static boolean isOverdue(@NonNull TaskEntity task, @NonNull LocalDate today) {
        return task.status.isOpen() && task.dueDate != null && task.dueDate < today.toEpochDay();
    }

    public static boolean isDueOn(@NonNull TaskEntity task, @NonNull LocalDate day) {
        return task.dueDate != null && task.dueDate == day.toEpochDay();
    }

    /** Open and due after today. */
    public static boolean isUpcoming(@NonNull TaskEntity task, @NonNull LocalDate today) {
        return task.status.isOpen() && task.dueDate != null && task.dueDate > today.toEpochDay();
    }

    /** Whole-number percentage, rounded to nearest; 0 when there is nothing to complete. */
    public static int completionRate(int completed, int total) {
        if (total <= 0) {
            return 0;
        }
        return (completed * 100 + total / 2) / total;
    }

    /**
     * Returns a copy with the new status. {@code completedAt} is set when completing (kept if the task
     * was already completed) and cleared for every other status, so reopening a task clears it.
     */
    @NonNull
    public static TaskEntity withStatus(@NonNull TaskEntity task, @NonNull TaskStatus status, long nowMillis) {
        TaskEntity copy = task.copy();
        copy.status = status;
        if (status == TaskStatus.COMPLETED) {
            copy.completedAt = (task.status == TaskStatus.COMPLETED && task.completedAt != null)
                    ? task.completedAt
                    : nowMillis;
        } else {
            copy.completedAt = null;
        }
        return copy;
    }
}
