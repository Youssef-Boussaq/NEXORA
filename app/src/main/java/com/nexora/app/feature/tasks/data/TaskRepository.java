package com.nexora.app.feature.tasks.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.feature.tasks.domain.SubtaskProgress;
import com.nexora.app.feature.tasks.domain.TaskStatus;

import java.util.List;
import java.util.Map;

/**
 * Single access point to task data. Reads are observable LiveData; writes run on the disk thread and
 * report back on the main thread. Reminders are kept in sync with every write.
 */
public interface TaskRepository {

    @NonNull
    LiveData<List<TaskEntity>> observeTasks();

    @NonNull
    LiveData<List<TaskCategoryEntity>> observeCategories();

    /** Checklist progress by task id; tasks without a checklist are absent. */
    @NonNull
    LiveData<Map<Long, SubtaskProgress>> observeSubtaskProgress();

    /** Loads one task. Fails when the task does not exist. */
    void loadTask(long id, @NonNull ResultCallback<TaskEntity> callback);

    /** The checklist of a task, in order. */
    void loadSubtasks(long taskId, @NonNull ResultCallback<List<SubtaskEntity>> callback);

    /** Inserts when {@code task.id == 0}, otherwise updates. The checklist is left as it is. Delivers the task id. */
    default void save(@NonNull TaskEntity task, @NonNull ResultCallback<Long> callback) {
        save(task, null, callback);
    }

    /**
     * Like {@link #save(TaskEntity, ResultCallback)} and also replaces the checklist with {@code subtasks}
     * (null keeps it). Completing a repeating task here creates its next copy.
     */
    void save(@NonNull TaskEntity task, @Nullable List<SubtaskEntity> subtasks, @NonNull ResultCallback<Long> callback);

    /**
     * Changes the status (complete, reopen, cancel…) and maintains {@code completedAt} and the reminder.
     * Completing a repeating task creates its next copy; reopening it removes the copy that completion made.
     */
    void setStatus(long id, @NonNull TaskStatus status, @NonNull ResultCallback<Void> callback);

    void delete(long id, @NonNull ResultCallback<Void> callback);

    /** Blocking read for receivers and workers. Never call on the main thread. */
    TaskEntity getTaskBlocking(long id);

    /** Open tasks due on or before {@code epochDay}, earliest first (at most 30). Never call on the main thread. */
    @NonNull
    List<TaskEntity> getOpenTasksDueUpToBlocking(int epochDay);

    /** Open tasks whose reminder is still in the future. Never call on the main thread. */
    @NonNull
    List<TaskEntity> getFutureRemindersBlocking(long nowMillis);
}
