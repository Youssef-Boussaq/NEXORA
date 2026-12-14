package com.nexora.app.feature.tasks.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface SubtaskDao {

    @Query("SELECT * FROM subtask WHERE taskId = :taskId ORDER BY sortOrder, id")
    List<SubtaskEntity> getForTask(long taskId);

    /** Items done and total, per task that has a checklist. */
    @Query("SELECT taskId, COUNT(*) AS total, COALESCE(SUM(isDone), 0) AS done FROM subtask GROUP BY taskId")
    LiveData<List<SubtaskCount>> observeCounts();

    @Insert
    long insert(SubtaskEntity subtask);

    @Query("DELETE FROM subtask WHERE taskId = :taskId")
    int deleteForTask(long taskId);
}
