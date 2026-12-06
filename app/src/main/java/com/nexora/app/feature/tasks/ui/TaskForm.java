package com.nexora.app.feature.tasks.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.feature.tasks.domain.ReminderOffset;
import com.nexora.app.feature.tasks.domain.TaskPriority;
import com.nexora.app.feature.tasks.domain.TaskStatus;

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
        return c;
    }
}
