package com.nexora.app.feature.habits.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.nexora.app.feature.habits.domain.HabitCategory;
import com.nexora.app.feature.habits.domain.HabitFrequency;

import java.util.Objects;

/**
 * A habit. Dates are epoch days, instants are epoch milliseconds.
 * Archiving keeps the habit and its history; deleting removes both.
 */
@Entity(
        tableName = "habit",
        indices = {
                @Index("isArchived"),
                @Index(value = "uuid", unique = true)
        })
public class HabitEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String uuid = "";

    @NonNull
    public String name = "";

    @NonNull
    public String description = "";

    @NonNull
    public HabitCategory category = HabitCategory.PERSONAL;

    @NonNull
    public HabitFrequency frequencyType = HabitFrequency.DAILY;

    /** Weekdays for WEEKLY_DAYS: Monday = 1, Tuesday = 2, … Sunday = 64. */
    public int daysOfWeekMask;

    /** Gap in days for INTERVAL habits. */
    public int intervalDays = 1;

    /** Completions needed per due day; 1 for a simple habit. */
    public int targetCount = 1;

    /** Optional unit shown next to the target, e.g. "glasses". */
    @NonNull
    public String targetUnit = "";

    /** First day the habit is due, as {@code LocalDate.toEpochDay()}. */
    public int startDate;

    /** Time of day of the daily reminder as minutes since midnight, or null when the habit has none. */
    @Nullable
    public Integer reminderTime;

    public boolean isArchived;

    @Nullable
    public Long archivedAt;

    public long createdAt;

    public long updatedAt;

    @NonNull
    public HabitEntity copy() {
        HabitEntity c = new HabitEntity();
        c.id = id;
        c.uuid = uuid;
        c.name = name;
        c.description = description;
        c.category = category;
        c.frequencyType = frequencyType;
        c.daysOfWeekMask = daysOfWeekMask;
        c.intervalDays = intervalDays;
        c.targetCount = targetCount;
        c.targetUnit = targetUnit;
        c.startDate = startDate;
        c.reminderTime = reminderTime;
        c.isArchived = isArchived;
        c.archivedAt = archivedAt;
        c.createdAt = createdAt;
        c.updatedAt = updatedAt;
        return c;
    }

    /** Field-by-field comparison, used by list diffing. */
    public boolean sameContent(@NonNull HabitEntity o) {
        return id == o.id
                && daysOfWeekMask == o.daysOfWeekMask
                && intervalDays == o.intervalDays
                && targetCount == o.targetCount
                && startDate == o.startDate
                && isArchived == o.isArchived
                && createdAt == o.createdAt
                && updatedAt == o.updatedAt
                && uuid.equals(o.uuid)
                && name.equals(o.name)
                && description.equals(o.description)
                && category == o.category
                && frequencyType == o.frequencyType
                && targetUnit.equals(o.targetUnit)
                && Objects.equals(archivedAt, o.archivedAt)
                && Objects.equals(reminderTime, o.reminderTime);
    }
}
