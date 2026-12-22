package com.nexora.app.feature.habits.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.nexora.app.core.common.ResultCallback;

import java.util.List;

/**
 * Single access point to habit data. Reads are observable LiveData; writes run on the disk thread
 * and report back on the main thread.
 */
public interface HabitRepository {

    /** Active habits first, then archived. */
    @NonNull
    LiveData<List<HabitEntity>> observeHabits();

    /** Every completion record of every habit. */
    @NonNull
    LiveData<List<HabitCompletionEntity>> observeCompletions();

    /** Loads one habit. Fails when it does not exist. */
    void loadHabit(long id, @NonNull ResultCallback<HabitEntity> callback);

    /** Inserts when {@code habit.id == 0}, otherwise updates. Delivers the habit id. */
    void save(@NonNull HabitEntity habit, @NonNull ResultCallback<Long> callback);

    /** Archiving hides a habit from daily use but keeps its history; restoring brings it back. */
    void setArchived(long id, boolean archived, @NonNull ResultCallback<Void> callback);

    /** Deletes the habit and its whole history. */
    void delete(long id, @NonNull ResultCallback<Void> callback);

    /**
     * Records how many times the habit was done on a day. A count of 0 clears the record; a larger
     * count is capped at the target. Fails if the habit is archived, not due that day, or the day is
     * in the future.
     */
    void setCompletionCount(long habitId, int epochDay, int count, @NonNull ResultCallback<Void> callback);

    /**
     * Sets the note of a check-in (empty text removes it). Fails when the day has no progress recorded:
     * a note belongs to a check-in.
     */
    void setNote(long habitId, int epochDay, @NonNull String note, @NonNull ResultCallback<Void> callback);

    /** Blocking reads for receivers, workers and the widget. Never call on the main thread. */
    @androidx.annotation.Nullable
    HabitEntity getHabitBlocking(long id);

    /** How many times the habit was done on a day (0 when there is no record). */
    int getCompletionCountBlocking(long habitId, int epochDay);

    @NonNull
    List<HabitEntity> getActiveWithReminderBlocking();

    @NonNull
    List<HabitEntity> getAllHabitsBlocking();

    @NonNull
    List<HabitCompletionEntity> getAllCompletionsBlocking();
}
