package com.nexora.app.feature.habits.ui;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.habits.data.HabitRepository;
import com.nexora.app.feature.habits.domain.HabitListBuilder;
import com.nexora.app.feature.habits.domain.HabitRowModel;
import com.nexora.app.feature.habits.domain.HabitRules;

import java.time.LocalDate;
import java.util.List;

/** Habits list logic: combines habits, completions and today's date into a UI state. */
public class HabitsViewModel extends ViewModel {

    private final HabitRepository repository;
    private final LiveData<List<HabitEntity>> habits;
    private final LiveData<List<HabitCompletionEntity>> completions;
    private final LiveData<LocalDate> today;
    private final MutableLiveData<Boolean> showArchived = new MutableLiveData<>(false);
    private final MediatorLiveData<HabitsUiState> state = new MediatorLiveData<>();
    private final MutableLiveData<Event<Integer>> messages = new MutableLiveData<>();

    public HabitsViewModel(@NonNull HabitRepository repository, @NonNull LiveData<LocalDate> today) {
        this.repository = repository;
        this.habits = repository.observeHabits();
        this.completions = repository.observeCompletions();
        this.today = today;
        state.addSource(habits, ignored -> rebuild());
        state.addSource(completions, ignored -> rebuild());
        state.addSource(today, ignored -> rebuild());
        state.addSource(showArchived, ignored -> rebuild());
    }

    @NonNull
    public LiveData<HabitsUiState> getState() {
        return state;
    }

    /** One-shot snackbar messages (string resource ids). */
    @NonNull
    public LiveData<Event<Integer>> getMessages() {
        return messages;
    }

    public void toggleShowArchived() {
        showArchived.setValue(!Boolean.TRUE.equals(showArchived.getValue()));
    }

    /** One tap on a habit's check button: add progress, or undo once the day is done. */
    public void onCheckTapped(@NonNull HabitRowModel row) {
        LocalDate day = today.getValue();
        if (day == null) {
            return;
        }
        if (row.habit.isArchived || !row.scheduledToday) {
            messages.setValue(new Event<>(R.string.habit_not_due_today));
            return;
        }
        int next = HabitRules.countAfterTap(row.habit, row.todayCount);
        repository.setCompletionCount(row.habit.id, (int) day.toEpochDay(), next, result -> {
            if (!result.isSuccess()) {
                messages.setValue(new Event<>(R.string.error_generic));
            }
        });
    }

    /** Adds several at once (up to the target) for a habit with a number goal. */
    public void addAmount(@NonNull HabitRowModel row, int amount) {
        LocalDate day = today.getValue();
        if (day == null || amount < 1) {
            return;
        }
        if (row.habit.isArchived || !row.scheduledToday) {
            messages.setValue(new Event<>(R.string.habit_not_due_today));
            return;
        }
        int next = Math.min(row.habit.targetCount, row.todayCount + amount);
        repository.setCompletionCount(row.habit.id, (int) day.toEpochDay(), next, result -> {
            if (!result.isSuccess()) {
                messages.setValue(new Event<>(R.string.error_generic));
            }
        });
    }

    public void setArchived(long habitId, boolean archived) {
        repository.setArchived(habitId, archived, result ->
                messages.setValue(new Event<>(!result.isSuccess() ? R.string.error_generic
                        : archived ? R.string.habit_archived : R.string.habit_restored)));
    }

    public void deleteHabit(long habitId) {
        repository.delete(habitId, result ->
                messages.setValue(new Event<>(result.isSuccess() ? R.string.habit_deleted : R.string.error_generic)));
    }

    private void rebuild() {
        List<HabitEntity> allHabits = habits.getValue();
        List<HabitCompletionEntity> allCompletions = completions.getValue();
        LocalDate day = today.getValue();
        if (allHabits == null || allCompletions == null || day == null) {
            return; // wait until every source has delivered its first value
        }
        boolean archivedShown = Boolean.TRUE.equals(showArchived.getValue());
        state.setValue(new HabitsUiState(
                HabitListBuilder.build(allHabits, allCompletions, day, archivedShown),
                HabitListBuilder.summary(allHabits, allCompletions, day),
                day,
                !allHabits.isEmpty(),
                archivedShown));
    }
}
