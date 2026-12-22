package com.nexora.app.feature.habits.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.nexora.app.feature.habits.domain.YearHeatmap;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.habits.data.HabitRepository;
import com.nexora.app.feature.habits.domain.DayState;
import com.nexora.app.feature.habits.domain.HabitRules;
import com.nexora.app.feature.habits.domain.HabitStatsCalculator;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** One habit in depth: streaks, weekly and monthly performance, and a month calendar you can edit. */
public class HabitDetailViewModel extends ViewModel {

    /** Immutable screen state. {@code habit} is null once the habit no longer exists (e.g. deleted). */
    public static final class State {
        @Nullable public final HabitEntity habit;
        @NonNull public final LocalDate today;
        @NonNull public final HabitStatsCalculator.Stats stats;
        @NonNull public final List<DayState> lastSevenDays;
        @NonNull public final HabitStatsCalculator.Progress week;
        @NonNull public final YearMonth month;
        @NonNull public final HabitStatsCalculator.Progress monthProgress;
        @NonNull public final List<HabitStatsCalculator.CalendarCell> cells;
        public final boolean canGoPrevious;
        public final boolean canGoNext;
        /** The past year, week by week. */
        @NonNull public final YearHeatmap.Cell[][] year;
        /** Notes of this habit by day (epoch day). */
        @NonNull public final Map<Integer, String> notes;

        State(@Nullable HabitEntity habit, @NonNull LocalDate today, @NonNull HabitStatsCalculator.Stats stats,
              @NonNull List<DayState> lastSevenDays, @NonNull HabitStatsCalculator.Progress week,
              @NonNull YearMonth month, @NonNull HabitStatsCalculator.Progress monthProgress,
              @NonNull List<HabitStatsCalculator.CalendarCell> cells, boolean canGoPrevious, boolean canGoNext,
              @NonNull YearHeatmap.Cell[][] year, @NonNull Map<Integer, String> notes) {
            this.year = year;
            this.notes = notes;
            this.habit = habit;
            this.today = today;
            this.stats = stats;
            this.lastSevenDays = lastSevenDays;
            this.week = week;
            this.month = month;
            this.monthProgress = monthProgress;
            this.cells = cells;
            this.canGoPrevious = canGoPrevious;
            this.canGoNext = canGoNext;
        }
    }

    private final HabitRepository repository;
    private final LiveData<List<HabitEntity>> habits;
    private final LiveData<List<HabitCompletionEntity>> completions;
    private final LiveData<LocalDate> today;
    private final MutableLiveData<YearMonth> month = new MutableLiveData<>();
    private final MediatorLiveData<State> state = new MediatorLiveData<>();
    private final MutableLiveData<Event<Integer>> messages = new MutableLiveData<>();
    private long habitId;
    private boolean started;

    public HabitDetailViewModel(@NonNull HabitRepository repository, @NonNull LiveData<LocalDate> today) {
        this.repository = repository;
        this.habits = repository.observeHabits();
        this.completions = repository.observeCompletions();
        this.today = today;
        state.addSource(habits, ignored -> rebuild());
        state.addSource(completions, ignored -> rebuild());
        state.addSource(today, ignored -> rebuild());
        state.addSource(month, ignored -> rebuild());
    }

    /** Chooses the habit to show. Runs only once, so rotation keeps the month the user navigated to. */
    public void start(long habitId) {
        if (started) {
            return;
        }
        started = true;
        this.habitId = habitId;
        // TodayLiveData always holds a value; "today" must come from the injected clock, never the device.
        month.setValue(YearMonth.from(Objects.requireNonNull(today.getValue(), "today")));
    }

    @NonNull
    public LiveData<State> getState() {
        return state;
    }

    @NonNull
    public LiveData<Event<Integer>> getMessages() {
        return messages;
    }

    public void showPreviousMonth() {
        YearMonth current = month.getValue();
        if (current != null) {
            month.setValue(current.minusMonths(1));
        }
    }

    public void showNextMonth() {
        YearMonth current = month.getValue();
        if (current != null) {
            month.setValue(current.plusMonths(1));
        }
    }

    /** Tapping a day in the calendar completes it fully or clears it (fixes a forgotten day). */
    public void onDayTapped(@NonNull LocalDate date, @NonNull HabitEntity habit, int currentCount) {
        LocalDate day = today.getValue();
        if (day == null) {
            return;
        }
        int next = HabitRules.countAfterCalendarTap(habit, currentCount);
        if (next > 0 && !HabitRules.canRecord(habit, date.toEpochDay(), day)) {
            messages.setValue(new Event<>(R.string.habit_day_not_editable));
            return;
        }
        repository.setCompletionCount(habit.id, (int) date.toEpochDay(), next, result -> {
            if (!result.isSuccess()) {
                messages.setValue(new Event<>(R.string.error_generic));
            }
        });
    }

    /** Saves (or clears) the note of a day that has progress. */
    public void saveNote(@NonNull LocalDate date, int currentCount, @NonNull String note) {
        if (currentCount <= 0) {
            messages.setValue(new Event<>(R.string.habit_note_needs_checkin));
            return;
        }
        if (note.trim().length() > HabitRules.MAX_NOTE_LENGTH) {
            messages.setValue(new Event<>(R.string.habit_note_too_long));
            return;
        }
        repository.setNote(habitId, (int) date.toEpochDay(), note, result -> messages.setValue(new Event<>(
                result.isSuccess() ? R.string.habit_note_saved : R.string.error_generic)));
    }

    private Map<Integer, String> notesOf(List<HabitCompletionEntity> all) {
        Map<Integer, String> notes = new java.util.HashMap<>();
        for (HabitCompletionEntity record : all) {
            if (record.habitId == habitId && !record.note.isEmpty()) {
                notes.put(record.date, record.note);
            }
        }
        return notes;
    }

    private void rebuild() {
        List<HabitEntity> allHabits = habits.getValue();
        List<HabitCompletionEntity> allCompletions = completions.getValue();
        LocalDate day = today.getValue();
        YearMonth shown = month.getValue();
        if (allHabits == null || allCompletions == null || day == null || shown == null) {
            return;
        }
        HabitEntity habit = null;
        for (HabitEntity h : allHabits) {
            if (h.id == habitId) {
                habit = h;
            }
        }
        long todayEpoch = day.toEpochDay();
        if (habit == null) {
            state.setValue(new State(null, day, new HabitStatsCalculator.Stats(0, 0, 0, 0, 0),
                    java.util.Collections.emptyList(), new HabitStatsCalculator.Progress(0, 0), shown,
                    new HabitStatsCalculator.Progress(0, 0), java.util.Collections.emptyList(), false, false,
                    new YearHeatmap.Cell[0][0], java.util.Collections.emptyMap()));
            return;
        }
        Map<Integer, Integer> counts = HabitStatsCalculator.countsFor(allCompletions, habitId);
        YearMonth startMonth = YearMonth.from(LocalDate.ofEpochDay(habit.startDate));
        state.setValue(new State(
                habit,
                day,
                HabitStatsCalculator.compute(habit, counts, todayEpoch),
                HabitStatsCalculator.lastDays(habit, counts, todayEpoch, 7),
                HabitStatsCalculator.weekProgress(habit, counts, todayEpoch),
                shown,
                HabitStatsCalculator.monthProgress(habit, counts, shown, todayEpoch),
                HabitStatsCalculator.monthCells(habit, counts, shown, todayEpoch),
                shown.isAfter(startMonth),
                shown.isBefore(YearMonth.from(day)),
                YearHeatmap.build(habit, counts, day),
                notesOf(allCompletions)));
    }
}
