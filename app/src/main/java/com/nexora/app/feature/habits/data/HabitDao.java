package com.nexora.app.feature.habits.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface HabitDao {

    /** Active habits first, then archived, each alphabetical. */
    @Query("SELECT * FROM habit ORDER BY isArchived, name COLLATE NOCASE, id")
    LiveData<List<HabitEntity>> observeAll();

    /** Every completion record; the domain layer groups them per habit. */
    @Query("SELECT * FROM habit_completion ORDER BY date")
    LiveData<List<HabitCompletionEntity>> observeAllCompletions();

    @Query("SELECT * FROM habit WHERE id = :id")
    HabitEntity getById(long id);

    @Insert
    long insert(HabitEntity habit);

    @Update
    int update(HabitEntity habit);

    /** Also deletes the habit's completion history (ON DELETE CASCADE). */
    @Query("DELETE FROM habit WHERE id = :id")
    int deleteById(long id);

    /** Inserts or replaces the record for (habitId, date) in one atomic statement. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long upsertCompletion(HabitCompletionEntity completion);

    @Query("DELETE FROM habit_completion WHERE habitId = :habitId AND date = :date")
    int deleteCompletion(long habitId, int date);

    @Query("SELECT * FROM habit_completion WHERE habitId = :habitId AND date = :date")
    HabitCompletionEntity getCompletion(long habitId, int date);

    @Query("SELECT COUNT(*) FROM habit_completion WHERE habitId = :habitId")
    int countCompletions(long habitId);
}
