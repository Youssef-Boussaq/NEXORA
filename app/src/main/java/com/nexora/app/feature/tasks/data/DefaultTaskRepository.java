package com.nexora.app.feature.tasks.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.notification.ReminderScheduler;
import com.nexora.app.core.time.Clock;
import com.nexora.app.feature.tasks.domain.TaskRules;
import com.nexora.app.feature.tasks.domain.TaskStatus;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;

public final class DefaultTaskRepository implements TaskRepository {

    private final TaskDao taskDao;
    private final TaskCategoryDao categoryDao;
    private final AppExecutors executors;
    private final Clock clock;
    private final ReminderScheduler reminders;

    public DefaultTaskRepository(@NonNull TaskDao taskDao, @NonNull TaskCategoryDao categoryDao,
                                 @NonNull AppExecutors executors, @NonNull Clock clock,
                                 @NonNull ReminderScheduler reminders) {
        this.taskDao = taskDao;
        this.categoryDao = categoryDao;
        this.executors = executors;
        this.clock = clock;
        this.reminders = reminders;
    }

    @NonNull
    @Override
    public LiveData<List<TaskEntity>> observeTasks() {
        return taskDao.observeAll();
    }

    @NonNull
    @Override
    public LiveData<List<TaskCategoryEntity>> observeCategories() {
        return categoryDao.observeAll();
    }

    @Override
    public void loadTask(long id, @NonNull ResultCallback<TaskEntity> callback) {
        run(() -> {
            TaskEntity task = taskDao.getById(id);
            if (task == null) {
                throw new IllegalStateException("Task " + id + " not found");
            }
            return task;
        }, callback);
    }

    @Override
    public void save(@NonNull TaskEntity task, @NonNull ResultCallback<Long> callback) {
        TaskEntity copy = task.copy(); // the caller may keep editing its instance
        run(() -> {
            long now = clock.nowMillis();
            copy.updatedAt = now;
            if (copy.id == 0) {
                if (copy.uuid.isEmpty()) {
                    copy.uuid = UUID.randomUUID().toString();
                }
                copy.createdAt = now;
                copy.id = taskDao.insert(copy);
            } else {
                taskDao.update(copy);
            }
            syncReminder(copy, now);
            return copy.id;
        }, callback);
    }

    @Override
    public void setStatus(long id, @NonNull TaskStatus status, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            TaskEntity current = taskDao.getById(id);
            if (current == null) {
                throw new IllegalStateException("Task " + id + " not found");
            }
            long now = clock.nowMillis();
            TaskEntity updated = TaskRules.withStatus(current, status, now);
            updated.updatedAt = now;
            taskDao.update(updated);
            syncReminder(updated, now);
            return null;
        }, callback);
    }

    @Override
    public void delete(long id, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            reminders.cancel(id);
            taskDao.deleteById(id);
            return null;
        }, callback);
    }

    @Override
    public TaskEntity getTaskBlocking(long id) {
        return taskDao.getById(id);
    }

    @NonNull
    @Override
    public List<TaskEntity> getFutureRemindersBlocking(long nowMillis) {
        return taskDao.getFutureReminders(nowMillis);
    }

    /** A reminder is scheduled only for an open task whose reminder lies in the future. */
    private void syncReminder(TaskEntity task, long nowMillis) {
        if (task.status.isOpen() && task.reminderAt != null && task.reminderAt > nowMillis) {
            reminders.schedule(task.id, task.reminderAt);
        } else {
            reminders.cancel(task.id);
        }
    }

    private <T> void run(Callable<T> work, ResultCallback<T> callback) {
        executors.diskIO().execute(() -> {
            Result<T> result;
            try {
                result = Result.success(work.call());
            } catch (Exception e) {
                result = Result.failure(e);
            }
            Result<T> finalResult = result;
            executors.mainThread().execute(() -> callback.onResult(finalResult));
        });
    }
}
