package com.nexora.app.feature.tasks.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.database.TransactionRunner;
import com.nexora.app.core.notification.ReminderScheduler;
import com.nexora.app.core.time.Clock;
import com.nexora.app.feature.tasks.domain.SubtaskProgress;
import com.nexora.app.feature.tasks.domain.TaskRules;
import com.nexora.app.feature.tasks.domain.TaskStatus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;

public final class DefaultTaskRepository implements TaskRepository {

    private final TaskDao taskDao;
    private final TaskCategoryDao categoryDao;
    private final SubtaskDao subtaskDao;
    private final AppExecutors executors;
    private final Clock clock;
    private final ReminderScheduler reminders;
    private final TransactionRunner transactions;
    private final LiveData<Map<Long, SubtaskProgress>> progress;

    public DefaultTaskRepository(@NonNull TaskDao taskDao, @NonNull TaskCategoryDao categoryDao,
                                 @NonNull SubtaskDao subtaskDao, @NonNull AppExecutors executors,
                                 @NonNull Clock clock, @NonNull ReminderScheduler reminders,
                                 @NonNull TransactionRunner transactions) {
        this.taskDao = taskDao;
        this.categoryDao = categoryDao;
        this.subtaskDao = subtaskDao;
        this.executors = executors;
        this.clock = clock;
        this.reminders = reminders;
        this.transactions = transactions;
        this.progress = Transformations.map(subtaskDao.observeCounts(), counts -> {
            Map<Long, SubtaskProgress> map = new HashMap<>();
            if (counts != null) {
                for (SubtaskCount count : counts) {
                    map.put(count.taskId, new SubtaskProgress(count.done, count.total));
                }
            }
            return map;
        });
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

    @NonNull
    @Override
    public LiveData<Map<Long, SubtaskProgress>> observeSubtaskProgress() {
        return progress;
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
    public void loadSubtasks(long taskId, @NonNull ResultCallback<List<SubtaskEntity>> callback) {
        run(() -> subtaskDao.getForTask(taskId), callback);
    }

    @Override
    public void save(@NonNull TaskEntity task, @Nullable List<SubtaskEntity> subtasks,
                     @NonNull ResultCallback<Long> callback) {
        TaskEntity copy = task.copy(); // the caller may keep editing its instance
        List<SubtaskEntity> items = copyAll(subtasks);
        run(() -> transactions.call(() -> {
            long now = clock.nowMillis();
            copy.updatedAt = now;
            TaskEntity previous = copy.id == 0 ? null : taskDao.getById(copy.id);
            if (copy.id == 0) {
                if (copy.uuid.isEmpty()) {
                    copy.uuid = UUID.randomUUID().toString();
                }
                copy.createdAt = now;
            }
            if (copy.recurrenceType.isRepeating() && copy.recurrenceSeries.isEmpty()) {
                copy.recurrenceSeries = copy.uuid; // the first task of a series names it
            }
            if (copy.id == 0) {
                copy.id = taskDao.insert(copy);
            } else {
                taskDao.update(copy);
            }
            if (items != null) {
                replaceSubtasks(copy.id, items);
            }
            syncReminder(copy, now);
            afterStatusChange(previous, copy, now);
            return copy.id;
        }), callback);
    }

    @Override
    public void setStatus(long id, @NonNull TaskStatus status, @NonNull ResultCallback<Void> callback) {
        run(() -> transactions.call(() -> {
            TaskEntity current = taskDao.getById(id);
            if (current == null) {
                throw new IllegalStateException("Task " + id + " not found");
            }
            long now = clock.nowMillis();
            TaskEntity updated = TaskRules.withStatus(current, status, now);
            updated.updatedAt = now;
            taskDao.update(updated);
            syncReminder(updated, now);
            afterStatusChange(current, updated, now);
            return null;
        }), callback);
    }

    @Override
    public void delete(long id, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            reminders.cancel(id);
            taskDao.deleteById(id); // its checklist goes with it (foreign key cascade)
            return null;
        }, callback);
    }

    @Override
    public TaskEntity getTaskBlocking(long id) {
        return taskDao.getById(id);
    }

    @NonNull
    @Override
    public List<TaskEntity> getOpenTasksDueUpToBlocking(int epochDay) {
        return taskDao.getOpenDueUpTo(epochDay);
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

    /**
     * Completing a repeating task creates the next copy (unless one is already open); reopening it removes the
     * copy that its completion made, so ticking and unticking never leaves two.
     */
    private void afterStatusChange(@Nullable TaskEntity before, @NonNull TaskEntity after, long now) {
        if (before == null || !after.recurrenceType.isRepeating()) {
            return;
        }
        if (before.status.isOpen() && after.status == TaskStatus.COMPLETED) {
            spawnNext(after, now);
        } else if (before.status == TaskStatus.COMPLETED && after.status.isOpen() && before.completedAt != null) {
            for (TaskEntity copy : taskDao.findPristineCopies(after.recurrenceSeries, after.id, before.completedAt)) {
                reminders.cancel(copy.id);
                taskDao.deleteById(copy.id);
            }
        }
    }

    private void spawnNext(TaskEntity completed, long now) {
        if (taskDao.countOpenInSeries(completed.recurrenceSeries, completed.id) > 0) {
            return; // the next copy is already there
        }
        TaskEntity next = TaskRules.spawnNext(completed, clock.today(), clock.zone(), now);
        if (next == null) {
            return;
        }
        next.uuid = UUID.randomUUID().toString();
        next.id = taskDao.insert(next);
        List<SubtaskEntity> items = new ArrayList<>();
        for (SubtaskEntity item : subtaskDao.getForTask(completed.id)) {
            SubtaskEntity fresh = item.copy();
            fresh.id = 0;
            fresh.isDone = false; // the checklist starts again
            items.add(fresh);
        }
        replaceSubtasks(next.id, items);
        syncReminder(next, now);
    }

    private void replaceSubtasks(long taskId, List<SubtaskEntity> items) {
        subtaskDao.deleteForTask(taskId);
        int order = 0;
        for (SubtaskEntity item : items) {
            SubtaskEntity row = item.copy();
            row.id = 0;
            row.taskId = taskId;
            row.sortOrder = order++;
            subtaskDao.insert(row);
        }
    }

    @Nullable
    private static List<SubtaskEntity> copyAll(@Nullable List<SubtaskEntity> items) {
        if (items == null) {
            return null;
        }
        List<SubtaskEntity> copies = new ArrayList<>(items.size());
        for (SubtaskEntity item : items) {
            copies.add(item.copy());
        }
        return copies;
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
