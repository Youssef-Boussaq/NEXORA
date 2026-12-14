package com.nexora.app.feature.tasks;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.feature.tasks.data.SubtaskEntity;
import com.nexora.app.feature.tasks.data.TaskCategoryEntity;
import com.nexora.app.feature.tasks.domain.SubtaskProgress;
import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.data.TaskRepository;
import com.nexora.app.feature.tasks.domain.TaskRules;
import com.nexora.app.feature.tasks.domain.TaskStatus;

import java.util.ArrayList;
import java.util.List;

/** In-memory {@link TaskRepository} that answers synchronously, for ViewModel tests. */
public final class FakeTaskRepository implements TaskRepository {

    public final MutableLiveData<List<TaskEntity>> tasks = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<List<TaskCategoryEntity>> categories = new MutableLiveData<>(defaultCategories());

    public final List<TaskEntity> saved = new ArrayList<>();
    public final List<Long> deleted = new ArrayList<>();
    public boolean failNextWrite;
    public long nowMillis = 1_000L;
    private long nextId = 100;

    public static List<TaskCategoryEntity> defaultCategories() {
        List<TaskCategoryEntity> list = new ArrayList<>();
        String[] names = {"Personal", "Work"};
        for (int i = 0; i < names.length; i++) {
            TaskCategoryEntity c = new TaskCategoryEntity();
            c.id = i + 1;
            c.name = names[i];
            c.sortOrder = i;
            list.add(c);
        }
        return list;
    }

    public void setTasks(TaskEntity... items) {
        List<TaskEntity> list = new ArrayList<>();
        for (TaskEntity t : items) list.add(t);
        tasks.setValue(list);
    }

    @NonNull @Override public LiveData<List<TaskEntity>> observeTasks() { return tasks; }

    @NonNull @Override public LiveData<List<TaskCategoryEntity>> observeCategories() { return categories; }

    @Override
    public void loadTask(long id, @NonNull ResultCallback<TaskEntity> callback) {
        for (TaskEntity t : tasks.getValue()) {
            if (t.id == id) {
                callback.onResult(Result.success(t.copy()));
                return;
            }
        }
        callback.onResult(Result.failure(new IllegalStateException("missing")));
    }

    public final MutableLiveData<java.util.Map<Long, SubtaskProgress>> progress = new MutableLiveData<>(new java.util.HashMap<>());
    public final java.util.Map<Long, List<SubtaskEntity>> subtasksOf = new java.util.HashMap<>();
    public final List<List<SubtaskEntity>> savedSubtasks = new ArrayList<>();

    @NonNull @Override public LiveData<java.util.Map<Long, SubtaskProgress>> observeSubtaskProgress() { return progress; }

    @Override
    public void loadSubtasks(long taskId, @NonNull ResultCallback<List<SubtaskEntity>> callback) {
        List<SubtaskEntity> items = subtasksOf.get(taskId);
        callback.onResult(Result.success(items == null ? new ArrayList<>() : items));
    }

    @Override
    public void save(@NonNull TaskEntity task, @androidx.annotation.Nullable List<SubtaskEntity> subtasks,
                     @NonNull ResultCallback<Long> callback) {
        if (consumeFailure(callback)) return;
        savedSubtasks.add(subtasks);
        TaskEntity copy = task.copy();
        if (copy.id == 0) copy.id = nextId++;
        saved.add(copy);
        callback.onResult(Result.success(copy.id));
    }

    @Override
    public void setStatus(long id, @NonNull TaskStatus status, @NonNull ResultCallback<Void> callback) {
        if (consumeFailure(callback)) return;
        List<TaskEntity> updated = new ArrayList<>();
        for (TaskEntity t : tasks.getValue()) {
            updated.add(t.id == id ? TaskRules.withStatus(t, status, nowMillis) : t);
        }
        tasks.setValue(updated);
        callback.onResult(Result.success(null));
    }

    @Override
    public void delete(long id, @NonNull ResultCallback<Void> callback) {
        if (consumeFailure(callback)) return;
        deleted.add(id);
        callback.onResult(Result.success(null));
    }

    @Override public TaskEntity getTaskBlocking(long id) { return null; }

    @NonNull @Override public List<TaskEntity> getOpenTasksDueUpToBlocking(int epochDay) { return new ArrayList<>(); }

    @NonNull @Override public List<TaskEntity> getFutureRemindersBlocking(long nowMillis) { return new ArrayList<>(); }

    private <T> boolean consumeFailure(ResultCallback<T> callback) {
        if (failNextWrite) {
            failNextWrite = false;
            callback.onResult(Result.failure(new RuntimeException("boom")));
            return true;
        }
        return false;
    }
}
