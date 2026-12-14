package com.nexora.app.feature.tasks.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.feature.tasks.data.TaskEntity;

import java.time.LocalDate;
import java.time.ZoneId;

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
     * The task that replaces a completed repeating task: same content, next due date, back to pending, its
     * reminder moved by the same distance. Null when the task does not repeat or has no date.
     */
    @Nullable
    public static TaskEntity spawnNext(@NonNull TaskEntity completed, @NonNull LocalDate today,
                                       @NonNull ZoneId zone, long nowMillis) {
        if (!completed.recurrenceType.isRepeating() || completed.dueDate == null) {
            return null;
        }
        LocalDate due = LocalDate.ofEpochDay(completed.dueDate);
        int anchor = completed.recurrenceAnchorDay > 0 ? completed.recurrenceAnchorDay : due.getDayOfMonth();
        LocalDate next = RecurrenceRules.nextAfterCompletion(
                completed.recurrenceType, completed.recurrenceInterval, anchor, due, today);

        TaskEntity copy = completed.copy();
        copy.id = 0;
        copy.uuid = "";
        copy.status = TaskStatus.PENDING;
        copy.completedAt = null;
        copy.dueDate = (int) next.toEpochDay();
        copy.recurrenceAnchorDay = anchor;
        copy.recurrenceSeries = completed.recurrenceSeries.isEmpty() ? completed.uuid : completed.recurrenceSeries;
        if (completed.reminderAt != null) {
            ReminderOffset offset = ReminderPlanner.inferOffset(
                    completed.dueDate, completed.startTime, completed.reminderAt, zone);
            copy.reminderAt = ReminderPlanner.computeReminderAt(copy.dueDate, completed.startTime, offset, zone);
        }
        copy.createdAt = nowMillis;
        copy.updatedAt = nowMillis;
        return copy;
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
