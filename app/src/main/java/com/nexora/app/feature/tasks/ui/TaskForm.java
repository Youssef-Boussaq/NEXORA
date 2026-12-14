package com.nexora.app.feature.tasks.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.feature.tasks.domain.RecurrenceRules;
import com.nexora.app.feature.tasks.domain.RecurrenceType;
import com.nexora.app.feature.tasks.domain.ReminderOffset;
import com.nexora.app.feature.tasks.domain.TaskPriority;
import com.nexora.app.feature.tasks.domain.TaskStatus;

import java.util.ArrayList;
import java.util.List;

/** The values currently in the task editor. The ViewModel publishes copies, never this instance. */
public final class TaskForm {

    @NonNull public String title = "";
    @NonNull public String description = "";
    @NonNull public TaskPriority priority = TaskPriority.MEDIUM;
    @NonNull public TaskStatus status = TaskStatus.PENDING;
    /** 0 until the categories have loaded and the default is chosen. */
    public long categoryId;
    @Nullable public Integer dueDate;
    @Nullable public Integer startTime;
    public boolean reminderEnabled;
    @NonNull public ReminderOffset reminderOffset = ReminderOffset.AT_TIME;
    @NonNull public RecurrenceType recurrence = RecurrenceType.NONE;
    /** Days for "every N days"; kept even while another repeat is chosen. */
    public int recurrenceInterval = RecurrenceRules.MIN_INTERVAL;
    @NonNull public List<String> tags = new ArrayList<>();
    @NonNull public List<ChecklistItem> checklist = new ArrayList<>();

    /** One checklist line in the editor. */
    public static final class ChecklistItem {
        @NonNull public final String title;
        public final boolean done;

        public ChecklistItem(@NonNull String title, boolean done) {
            this.title = title;
            this.done = done;
        }
    }

    @NonNull
    public TaskForm copy() {
        TaskForm c = new TaskForm();
        c.title = title;
        c.description = description;
        c.priority = priority;
        c.status = status;
        c.categoryId = categoryId;
        c.dueDate = dueDate;
        c.startTime = startTime;
        c.reminderEnabled = reminderEnabled;
        c.reminderOffset = reminderOffset;
        c.recurrence = recurrence;
        c.recurrenceInterval = recurrenceInterval;
        c.tags = new ArrayList<>(tags);
        c.checklist = new ArrayList<>(checklist); // items are immutable, so a shallow copy is enough
        return c;
    }
}
