package com.nexora.app.feature.tasks.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.nexora.app.feature.tasks.domain.RecurrenceType;
import com.nexora.app.feature.tasks.domain.TaskPriority;
import com.nexora.app.feature.tasks.domain.TaskStatus;

import java.util.Objects;

/**
 * A task. Dates are epoch days, times are minutes of the day, instants are epoch milliseconds.
 * Room entities use public mutable fields by convention.
 */
@Entity(
        tableName = "task",
        foreignKeys = @ForeignKey(
                entity = TaskCategoryEntity.class,
                parentColumns = "id",
                childColumns = "categoryId",
                onDelete = ForeignKey.RESTRICT),
        indices = {
                @Index("dueDate"),
                @Index(value = {"status", "dueDate"}),
                @Index("categoryId"),
                @Index(value = "uuid", unique = true)
        })
public class TaskEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String uuid = "";

    @NonNull
    public String title = "";

    @NonNull
    public String description = "";

    @NonNull
    public TaskPriority priority = TaskPriority.MEDIUM;

    @NonNull
    public TaskStatus status = TaskStatus.PENDING;

    public long categoryId;

    /** Due date as {@code LocalDate.toEpochDay()}, or null when the task has no date. */
    @Nullable
    public Integer dueDate;

    /** Optional start time as minutes since midnight. */
    @Nullable
    public Integer startTime;

    /** Absolute reminder time in epoch milliseconds, or null when there is no reminder. */
    @Nullable
    public Long reminderAt;

    /** When the task was completed, or null. Set only while the status is COMPLETED. */
    @Nullable
    public Long completedAt;

    /** Short labels, comma-separated (see TaskTags). Empty when there are none. */
    @NonNull
    @ColumnInfo(defaultValue = "''")
    public String tags = "";

    /** How the task comes back after it is completed (see RecurrenceRules). */
    @NonNull
    @ColumnInfo(defaultValue = "'NONE'")
    public RecurrenceType recurrenceType = RecurrenceType.NONE;

    /** Days between repeats, used only by EVERY_N_DAYS. */
    @ColumnInfo(defaultValue = "1")
    public int recurrenceInterval = 1;

    /** Day of the month a MONTHLY task started on, so a short month does not move it for good. 0 = unset. */
    @ColumnInfo(defaultValue = "0")
    public int recurrenceAnchorDay;

    /** Uuid of the first task of a repeating series; every copy keeps it. Empty for tasks that do not repeat. */
    @NonNull
    @ColumnInfo(defaultValue = "''")
    public String recurrenceSeries = "";

    public long createdAt;

    public long updatedAt;

    /** Independent copy, so edits never mutate an instance that LiveData already delivered. */
    @NonNull
    public TaskEntity copy() {
        TaskEntity c = new TaskEntity();
        c.id = id;
        c.uuid = uuid;
        c.title = title;
        c.description = description;
        c.priority = priority;
        c.status = status;
        c.categoryId = categoryId;
        c.dueDate = dueDate;
        c.startTime = startTime;
        c.reminderAt = reminderAt;
        c.completedAt = completedAt;
        c.tags = tags;
        c.recurrenceType = recurrenceType;
        c.recurrenceInterval = recurrenceInterval;
        c.recurrenceAnchorDay = recurrenceAnchorDay;
        c.recurrenceSeries = recurrenceSeries;
        c.createdAt = createdAt;
        c.updatedAt = updatedAt;
        return c;
    }

    /** Field-by-field comparison, used by list diffing. */
    public boolean sameContent(@NonNull TaskEntity o) {
        return id == o.id
                && categoryId == o.categoryId
                && createdAt == o.createdAt
                && updatedAt == o.updatedAt
                && uuid.equals(o.uuid)
                && title.equals(o.title)
                && description.equals(o.description)
                && priority == o.priority
                && status == o.status
                && Objects.equals(dueDate, o.dueDate)
                && Objects.equals(startTime, o.startTime)
                && Objects.equals(reminderAt, o.reminderAt)
                && Objects.equals(completedAt, o.completedAt)
                && tags.equals(o.tags)
                && recurrenceType == o.recurrenceType
                && recurrenceInterval == o.recurrenceInterval
                && recurrenceAnchorDay == o.recurrenceAnchorDay
                && recurrenceSeries.equals(o.recurrenceSeries);
    }
}
