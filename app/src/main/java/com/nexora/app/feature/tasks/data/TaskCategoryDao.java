package com.nexora.app.feature.tasks.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface TaskCategoryDao {

    @Query("SELECT * FROM task_category ORDER BY sortOrder, id")
    LiveData<List<TaskCategoryEntity>> observeAll();

    @Query("SELECT * FROM task_category ORDER BY sortOrder, id")
    List<TaskCategoryEntity> getAll();

    @Insert
    long insert(TaskCategoryEntity category);
}
