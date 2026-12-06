package com.nexora.app.feature.tasks.ui;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.ViewModel;

import com.nexora.app.core.time.Clock;
import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.data.TaskRepository;
import com.nexora.app.feature.tasks.domain.TaskStatsCalculator;

import java.time.LocalDate;
import java.util.List;

/** Statistics screen: totals, completion rate and the last seven days. */
public class TaskInsightsViewModel extends ViewModel {

    /** Immutable screen state. */
    public static final class State {
        @NonNull public final TaskStatsCalculator.Summary summary;
        @NonNull public final List<TaskStatsCalculator.DayStat> week;

        State(@NonNull TaskStatsCalculator.Summary summary, @NonNull List<TaskStatsCalculator.DayStat> week) {
            this.summary = summary;
            this.week = week;
        }
    }

    private final LiveData<List<TaskEntity>> tasks;
    private final LiveData<LocalDate> today;
    private final Clock clock;
    private final MediatorLiveData<State> state = new MediatorLiveData<>();

    public TaskInsightsViewModel(@NonNull TaskRepository repository, @NonNull LiveData<LocalDate> today,
                                 @NonNull Clock clock) {
        this.tasks = repository.observeTasks();
        this.today = today;
        this.clock = clock;
        state.addSource(tasks, ignored -> rebuild());
        state.addSource(today, ignored -> rebuild());
    }

    @NonNull
    public LiveData<State> getState() {
        return state;
    }

    private void rebuild() {
        List<TaskEntity> all = tasks.getValue();
        LocalDate day = today.getValue();
        if (all == null || day == null) {
            return;
        }
        state.setValue(new State(
                TaskStatsCalculator.overall(all, day),
                TaskStatsCalculator.weekly(all, day, clock.zone())));
    }
}
