package com.nexora.app.feature.dashboard.ui;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.ViewModel;

import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.data.TaskRepository;
import com.nexora.app.feature.tasks.domain.TaskListBuilder;
import com.nexora.app.feature.tasks.domain.TaskStatsCalculator;

import java.time.LocalDate;
import java.util.List;

/**
 * Dashboard logic. It owns no rules of its own: it reuses the Tasks domain classes, so the numbers
 * here always match the Tasks screens.
 */
public class DashboardViewModel extends ViewModel {

    private static final int UP_NEXT_LIMIT = 3;

    /** Immutable screen state. */
    public static final class State {
        @NonNull public final LocalDate today;
        @NonNull public final TaskStatsCalculator.Summary tasks;
        @NonNull public final List<TaskEntity> upNext;

        State(@NonNull LocalDate today, @NonNull TaskStatsCalculator.Summary tasks, @NonNull List<TaskEntity> upNext) {
            this.today = today;
            this.tasks = tasks;
            this.upNext = upNext;
        }
    }

    private final LiveData<List<TaskEntity>> allTasks;
    private final LiveData<LocalDate> today;
    private final MediatorLiveData<State> state = new MediatorLiveData<>();

    public DashboardViewModel(@NonNull TaskRepository tasks, @NonNull LiveData<LocalDate> today) {
        this.allTasks = tasks.observeTasks();
        this.today = today;
        state.addSource(allTasks, ignored -> rebuild());
        state.addSource(today, ignored -> rebuild());
    }

    @NonNull
    public LiveData<State> getState() {
        return state;
    }

    private void rebuild() {
        List<TaskEntity> tasks = allTasks.getValue();
        LocalDate day = today.getValue();
        if (tasks == null || day == null) {
            return;
        }
        state.setValue(new State(
                day,
                TaskStatsCalculator.forToday(tasks, day),
                TaskListBuilder.nextTasks(tasks, day, UP_NEXT_LIMIT)));
    }
}
