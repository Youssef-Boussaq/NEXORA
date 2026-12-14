package com.nexora.app.feature.tasks.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.feature.tasks.data.TaskCategoryEntity;
import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.data.TaskRepository;
import com.nexora.app.feature.tasks.domain.SubtaskProgress;
import com.nexora.app.feature.tasks.domain.TaskListBuilder;
import com.nexora.app.feature.tasks.domain.TaskListItem;
import com.nexora.app.feature.tasks.domain.TaskQuery;
import com.nexora.app.feature.tasks.domain.TaskSort;
import com.nexora.app.feature.tasks.domain.TaskStatus;
import com.nexora.app.feature.tasks.domain.TaskTab;
import com.nexora.app.feature.tasks.domain.WeekDays;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Planner screen logic: combines tasks, categories, today's date and the user's query into a UI state. */
public class TasksViewModel extends ViewModel {

    private final TaskRepository repository;
    private final LiveData<List<TaskEntity>> tasks;
    private final LiveData<List<TaskCategoryEntity>> categories;
    private final LiveData<Map<Long, SubtaskProgress>> progress;
    private final LiveData<LocalDate> today;
    private final MutableLiveData<TaskQuery> query = new MutableLiveData<>(TaskQuery.initial());
    private final MediatorLiveData<TasksUiState> state = new MediatorLiveData<>();
    private final MutableLiveData<Event<Integer>> messages = new MutableLiveData<>();

    public TasksViewModel(@NonNull TaskRepository repository, @NonNull LiveData<LocalDate> today) {
        this.repository = repository;
        this.tasks = repository.observeTasks();
        this.categories = repository.observeCategories();
        this.progress = repository.observeSubtaskProgress();
        this.today = today;
        state.addSource(tasks, ignored -> rebuild());
        state.addSource(categories, ignored -> rebuild());
        state.addSource(progress, ignored -> rebuild());
        state.addSource(today, ignored -> rebuild());
        state.addSource(query, ignored -> rebuild());
    }

    @NonNull
    public LiveData<TasksUiState> getState() {
        return state;
    }

    /** One-shot snackbar messages (string resource ids). */
    @NonNull
    public LiveData<Event<Integer>> getMessages() {
        return messages;
    }

    public void setTab(@NonNull TaskTab tab) {
        update(current().withTab(tab));
    }

    /** Shows one day on the Today tab; choosing today goes back to following today. */
    public void selectDay(@NonNull LocalDate day) {
        update(current().withDay(day.equals(today.getValue()) ? null : (int) day.toEpochDay()));
    }

    /** Moves the strip by whole weeks, keeping the same weekday selected. */
    public void shiftWeek(int weeks) {
        Integer picked = current().day;
        LocalDate selected = picked == null ? today.getValue() : LocalDate.ofEpochDay(picked);
        if (selected != null) {
            selectDay(selected.plusWeeks(weeks));
        }
    }

    public void setCategory(long categoryId) {
        update(current().withCategory(categoryId));
    }

    public void setStatus(@Nullable TaskStatus status) {
        update(current().withStatus(status));
    }

    /** Searches title, description and tags of all tasks; empty text ends the search. */
    public void setSearch(@Nullable String text) {
        update(current().withSearch(text));
    }

    public void setSort(@NonNull TaskSort sort) {
        update(current().withSort(sort));
    }

    public void clearFilters() {
        update(current().withCategory(TaskQuery.ANY_CATEGORY).withStatus(null));
    }

    /** Ticks or unticks a task: completed tasks are reopened, anything else is completed. */
    public void toggleCompleted(@NonNull TaskEntity task) {
        TaskStatus target = task.status == TaskStatus.COMPLETED ? TaskStatus.PENDING : TaskStatus.COMPLETED;
        repository.setStatus(task.id, target, result -> {
            if (!result.isSuccess()) {
                messages.setValue(new Event<>(R.string.error_generic));
            }
        });
    }

    public void deleteTask(long taskId) {
        repository.delete(taskId, result ->
                messages.setValue(new Event<>(result.isSuccess() ? R.string.task_deleted : R.string.error_generic)));
    }

    @NonNull
    private TaskQuery current() {
        TaskQuery q = query.getValue();
        return q == null ? TaskQuery.initial() : q;
    }

    private void update(@NonNull TaskQuery next) {
        if (!next.equals(query.getValue())) {
            query.setValue(next);
        }
    }

    private void rebuild() {
        List<TaskEntity> allTasks = tasks.getValue();
        LocalDate day = today.getValue();
        List<TaskCategoryEntity> allCategories = categories.getValue();
        if (allTasks == null || day == null || allCategories == null) {
            return; // wait until every source has delivered its first value
        }
        TaskQuery q = current();
        Map<Long, SubtaskProgress> counts = progress.getValue();
        List<TaskListItem> items = TaskListBuilder.build(allTasks, q, day);
        if (counts != null && !counts.isEmpty()) {
            List<TaskListItem> withProgress = new ArrayList<>(items.size());
            for (TaskListItem item : items) {
                withProgress.add(item.type == TaskListItem.Type.TASK && item.task != null
                        ? item.withProgress(counts.get(item.task.id)) : item);
            }
            items = withProgress;
        }
        state.setValue(new TasksUiState(
                items,
                q,
                allCategories,
                day,
                !allTasks.isEmpty(),
                WeekDays.of(allTasks, q.day == null ? day : LocalDate.ofEpochDay(q.day), day)));
    }
}
