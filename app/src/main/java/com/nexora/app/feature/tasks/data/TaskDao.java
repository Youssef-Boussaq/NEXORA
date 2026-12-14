package com.nexora.app.feature.tasks.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface TaskDao {

    /** All tasks; filtering and sorting happen in the domain layer so the rules live in one place. */
    @Query("SELECT * FROM task ORDER BY dueDate IS NULL, dueDate, startTime IS NULL, startTime, id")
    LiveData<List<TaskEntity>> observeAll();

    @Query("SELECT * FROM task WHERE id = :id")
    TaskEntity getById(long id);

    /** Open tasks whose reminder is still in the future; used to restore alarms after a reboot. */
    @Query("SELECT * FROM task WHERE reminderAt IS NOT NULL AND reminderAt > :nowMillis "
            + "AND status IN ('PENDING', 'IN_PROGRESS')")
    List<TaskEntity> getFutureReminders(long nowMillis);

    /** Open tasks due on or before a day, earliest first: what the home-screen widget lists. */
    @Query("SELECT * FROM task WHERE status IN ('PENDING', 'IN_PROGRESS') AND dueDate IS NOT NULL "
            + "AND dueDate <= :epochDay ORDER BY dueDate, startTime IS NULL, startTime, id LIMIT 30")
    List<TaskEntity> getOpenDueUpTo(int epochDay);

    /** Other open tasks of the same repeating series: the next copy already exists. */
    @Query("SELECT COUNT(*) FROM task WHERE recurrenceSeries = :series AND id != :exceptId "
            + "AND status IN ('PENDING', 'IN_PROGRESS')")
    int countOpenInSeries(String series, long exceptId);

    /** Untouched copies made after {@code createdFrom}: what completing a task created, to undo with it. */
    @Query("SELECT * FROM task WHERE recurrenceSeries = :series AND id != :exceptId AND status = 'PENDING' "
            + "AND createdAt >= :createdFrom")
    List<TaskEntity> findPristineCopies(String series, long exceptId, long createdFrom);

    @Insert
    long insert(TaskEntity task);

    @Update
    int update(TaskEntity task);

    @Query("DELETE FROM task WHERE id = :id")
    int deleteById(long id);
}
