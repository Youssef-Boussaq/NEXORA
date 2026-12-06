package com.nexora.app.feature.tasks.domain;

import androidx.annotation.NonNull;

import com.nexora.app.feature.tasks.data.TaskEntity;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Task statistics for the Insights screen and the Dashboard. Cancelled tasks never count. */
public final class TaskStatsCalculator {

    /** Counts of tasks. {@code pending} means open (pending or in progress). */
    public static final class Summary {
        public final int total;
        public final int completed;
        public final int pending;
        public final int overdue;

        public Summary(int total, int completed, int pending, int overdue) {
            this.total = total;
            this.completed = completed;
            this.pending = pending;
            this.overdue = overdue;
        }

        public int completionRate() {
            return TaskRules.completionRate(completed, total);
        }
    }

    /** Completed and due counts for one calendar day. */
    public static final class DayStat {
        @NonNull public final LocalDate date;
        public final int due;
        public final int completed;

        public DayStat(@NonNull LocalDate date, int due, int completed) {
            this.date = date;
            this.due = due;
            this.completed = completed;
        }
    }

    private TaskStatsCalculator() {
    }

    /** All tasks ever created. */
    @NonNull
    public static Summary overall(@NonNull List<TaskEntity> tasks, @NonNull LocalDate today) {
        int total = 0, completed = 0, pending = 0, overdue = 0;
        for (TaskEntity task : tasks) {
            if (task.status == TaskStatus.CANCELLED) continue;
            total++;
            if (task.status == TaskStatus.COMPLETED) completed++;
            if (task.status.isOpen()) pending++;
            if (TaskRules.isOverdue(task, today)) overdue++;
        }
        return new Summary(total, completed, pending, overdue);
    }

    /** Tasks due today, plus the number of overdue tasks (which are always worth surfacing). */
    @NonNull
    public static Summary forToday(@NonNull List<TaskEntity> tasks, @NonNull LocalDate today) {
        int total = 0, completed = 0, pending = 0, overdue = 0;
        for (TaskEntity task : tasks) {
            if (task.status == TaskStatus.CANCELLED) continue;
            if (TaskRules.isOverdue(task, today)) overdue++;
            if (!TaskRules.isDueOn(task, today)) continue;
            total++;
            if (task.status == TaskStatus.COMPLETED) completed++;
            if (task.status.isOpen()) pending++;
        }
        return new Summary(total, completed, pending, overdue);
    }

    /** The last seven days, oldest first, ending today. */
    @NonNull
    public static List<DayStat> weekly(@NonNull List<TaskEntity> tasks, @NonNull LocalDate today,
                                       @NonNull ZoneId zone) {
        List<DayStat> days = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            int due = 0, completed = 0;
            for (TaskEntity task : tasks) {
                if (task.status != TaskStatus.CANCELLED && TaskRules.isDueOn(task, date)) {
                    due++;
                }
                if (task.status == TaskStatus.COMPLETED && task.completedAt != null) {
                    LocalDate completedOn = Instant.ofEpochMilli(task.completedAt).atZone(zone).toLocalDate();
                    if (completedOn.equals(date)) {
                        completed++;
                    }
                }
            }
            days.add(new DayStat(date, due, completed));
        }
        return days;
    }
}
