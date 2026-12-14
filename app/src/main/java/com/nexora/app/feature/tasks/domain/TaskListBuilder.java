package com.nexora.app.feature.tasks.domain;

import androidx.annotation.NonNull;

import com.nexora.app.feature.tasks.data.TaskEntity;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Turns the raw task list into what the planner shows: tab, filters, sort order and group headers. */
public final class TaskListBuilder {

    private TaskListBuilder() {
    }

    @NonNull
    public static List<TaskListItem> build(@NonNull List<TaskEntity> all, @NonNull TaskQuery query,
                                           @NonNull LocalDate today) {
        List<TaskEntity> selected = new ArrayList<>();
        for (TaskEntity task : all) {
            if (!matchesTab(task, query, today)) continue;
            if (query.isSearching() && !TaskSearch.matches(task, query.search)) continue;
            if (query.categoryId != TaskQuery.ANY_CATEGORY && task.categoryId != query.categoryId) continue;
            if (query.status != null && task.status != query.status) continue;
            selected.add(task);
        }
        selected.sort(comparator(query.sort));
        return group(selected, query.sort);
    }

    /** The next open tasks due today or later, earliest first (Dashboard "Up next"). */
    @NonNull
    public static List<TaskEntity> nextTasks(@NonNull List<TaskEntity> all, @NonNull LocalDate today, int limit) {
        List<TaskEntity> open = new ArrayList<>();
        long t = today.toEpochDay();
        for (TaskEntity task : all) {
            if (task.status.isOpen() && task.dueDate != null && task.dueDate >= t) {
                open.add(task);
            }
        }
        open.sort(comparator(TaskSort.DEADLINE));
        return open.size() > limit ? new ArrayList<>(open.subList(0, limit)) : open;
    }

    private static boolean matchesTab(TaskEntity task, TaskQuery query, LocalDate today) {
        if (query.isSearching()) {
            return true; // a search looks at every task, whatever the tab
        }
        // Cancelled tasks only appear in "All" or when explicitly filtered for.
        if (task.status == TaskStatus.CANCELLED && query.tab != TaskTab.ALL
                && query.status != TaskStatus.CANCELLED) {
            return false;
        }
        switch (query.tab) {
            case TODAY:
                return TaskRules.isDueOn(task, query.day == null ? today : LocalDate.ofEpochDay(query.day));
            case UPCOMING:
                return TaskRules.isUpcoming(task, today);
            case OVERDUE:
                return TaskRules.isOverdue(task, today);
            default:
                return true;
        }
    }

    private static Comparator<TaskEntity> comparator(TaskSort sort) {
        if (sort == TaskSort.PRIORITY) {
            return (a, b) -> {
                int c = Integer.compare(b.priority.rank(), a.priority.rank());
                if (c != 0) return c;
                c = Boolean.compare(!a.status.isOpen(), !b.status.isOpen());
                if (c != 0) return c;
                return byDeadline(a, b);
            };
        }
        return (a, b) -> {
            int c = compareNullsLast(a.dueDate, b.dueDate);
            if (c != 0) return c;
            c = Boolean.compare(!a.status.isOpen(), !b.status.isOpen()); // open tasks first within a day
            if (c != 0) return c;
            c = compareNullsLast(a.startTime, b.startTime);
            if (c != 0) return c;
            c = Integer.compare(b.priority.rank(), a.priority.rank());
            if (c != 0) return c;
            return Long.compare(a.id, b.id);
        };
    }

    private static int byDeadline(TaskEntity a, TaskEntity b) {
        int c = compareNullsLast(a.dueDate, b.dueDate);
        if (c != 0) return c;
        c = compareNullsLast(a.startTime, b.startTime);
        if (c != 0) return c;
        return Long.compare(a.id, b.id);
    }

    private static int compareNullsLast(Integer a, Integer b) {
        if (a == null && b == null) return 0;
        if (a == null) return 1;
        if (b == null) return -1;
        return Integer.compare(a, b);
    }

    private static List<TaskListItem> group(List<TaskEntity> sorted, TaskSort sort) {
        List<TaskListItem> items = new ArrayList<>();
        boolean first = true;
        Integer lastDay = null;
        TaskPriority lastPriority = null;
        for (TaskEntity task : sorted) {
            if (sort == TaskSort.PRIORITY) {
                if (first || task.priority != lastPriority) {
                    items.add(TaskListItem.priorityHeader(task.priority));
                    lastPriority = task.priority;
                }
            } else {
                boolean sameDay = lastDay == null ? task.dueDate == null : lastDay.equals(task.dueDate);
                if (first || !sameDay) {
                    items.add(TaskListItem.dateHeader(task.dueDate));
                    lastDay = task.dueDate;
                }
            }
            first = false;
            items.add(TaskListItem.task(task));
        }
        return items;
    }
}
