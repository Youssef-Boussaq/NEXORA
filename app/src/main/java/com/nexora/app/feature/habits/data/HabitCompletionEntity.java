package com.nexora.app.feature.habits.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Progress of one habit on one day. The unique (habitId, date) index guarantees a habit can never
 * have two records for the same day, however fast the user taps. Deleting the habit deletes its history.
 */
@Entity(
        tableName = "habit_completion",
        foreignKeys = @ForeignKey(
                entity = HabitEntity.class,
                parentColumns = "id",
                childColumns = "habitId",
                onDelete = ForeignKey.CASCADE),
        indices = @Index(value = {"habitId", "date"}, unique = true))
public class HabitCompletionEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public long habitId;

    /** The day, as {@code LocalDate.toEpochDay()}. */
    public int date;

    /** Times done that day (1 for a simple habit, up to the target for a counted one). */
    public int count;

    /** When the record was written, in epoch milliseconds. */
    public long completedAt;

    /** A short note about that day, or empty. */
    @NonNull
    @ColumnInfo(defaultValue = "''")
    public String note = "";
}
