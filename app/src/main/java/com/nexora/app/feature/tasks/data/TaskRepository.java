package com.nexora.app.feature.tasks.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.feature.tasks.domain.TaskStatus;

import java.util.List;

/**
 * Single access point to task data. Reads are observable LiveData; writes run on the disk thread and
 * report back on the main thread. Reminders are kept in sync with every write.
 */
public interface TaskRepository {

    @NonNull
    LiveData<List<TaskEntity>> observeTasks();

    @NonNull
    LiveData<List<TaskCategoryEntity>> observeCategories();

    /** Loads one task. Fails when the task does not exist. */
    void loadTask(long id, @NonNull ResultCallback<TaskEntity> callback);

    /** Inserts when {@code task.id == 0}, otherwise updates. Delivers the task id. */
    void save(@NonNull TaskEntity task, @NonNull ResultCallback<Long> callback);

    /** Changes the status (complete, reopen, cancel…) and maintains {@code completedAt} and the reminder. */
    void setStatus(long id, @NonNull TaskStatus status, @NonNull ResultCallback<Void> callback);

    void delete(long id, @NonNull ResultCallback<Void> callback);

    /** Blocking read for receivers and workers. Never call on the main thread. */
    TaskEntity getTaskBlocking(long id);

    /** Open tasks whose reminder is still in the future. Never call on the main thread. */
    @NonNull
    List<TaskEntity> getFutureRemindersBlocking(long nowMillis);
}
