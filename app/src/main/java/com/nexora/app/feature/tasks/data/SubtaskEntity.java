package com.nexora.app.feature.tasks.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** One checklist item of a task. Deleting the task deletes its items. */
@Entity(
        tableName = "subtask",
        foreignKeys = @ForeignKey(
                entity = TaskEntity.class,
                parentColumns = "id",
                childColumns = "taskId",
                onDelete = ForeignKey.CASCADE),
        indices = @Index("taskId"))
public class SubtaskEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public long taskId;

    @NonNull
    public String title = "";

    public boolean isDone;

    /** Position in the checklist, counting from 0. */
    public int sortOrder;

    @NonNull
    public SubtaskEntity copy() {
        SubtaskEntity c = new SubtaskEntity();
        c.id = id;
        c.taskId = taskId;
        c.title = title;
        c.isDone = isDone;
        c.sortOrder = sortOrder;
        return c;
    }
}
