package com.nexora.app.feature.tasks;

import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.domain.TaskPriority;
import com.nexora.app.feature.tasks.domain.TaskStatus;

import java.time.LocalDate;

/** Builders for task test data. The reference "today" is Monday 2026-03-16. */
public final class TestTasks {

    public static final LocalDate TODAY = LocalDate.of(2026, 3, 16);
    public static final int TODAY_EPOCH = (int) TODAY.toEpochDay();

    private TestTasks() {
    }

    /** A medium-priority pending task in category 1; {@code dayOffset} is relative to today, null for no date. */
    public static TaskEntity task(long id, String title, Integer dayOffset) {
        TaskEntity t = new TaskEntity();
        t.id = id;
        t.uuid = "uuid-" + id;
        t.title = title;
        t.categoryId = 1L;
        t.dueDate = dayOffset == null ? null : TODAY_EPOCH + dayOffset;
        t.createdAt = 1L;
        t.updatedAt = 1L;
        return t;
    }

    public static TaskEntity task(long id, String title, Integer dayOffset, TaskStatus status) {
        TaskEntity t = task(id, title, dayOffset);
        t.status = status;
        return t;
    }

    public static TaskEntity task(long id, String title, Integer dayOffset, TaskPriority priority) {
        TaskEntity t = task(id, title, dayOffset);
        t.priority = priority;
        return t;
    }
}
