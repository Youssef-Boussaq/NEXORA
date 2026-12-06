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

    @Insert
    long insert(TaskEntity task);

    @Update
    int update(TaskEntity task);

    @Query("DELETE FROM task WHERE id = :id")
    int deleteById(long id);
}
