package com.nexora.app.feature.tasks.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** A task category such as Personal or Work. The five defaults are seeded when the database is created. */
@Entity(
        tableName = "task_category",
        indices = @Index(value = "name", unique = true))
public class TaskCategoryEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String name = "";

    @NonNull
    public String iconKey = "";

    @NonNull
    public String colorKey = "";

    public boolean isDefault;

    public int sortOrder;
}
