package com.nexora.app.feature.habits.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitEntity;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Statistics, weekly and monthly performance and calendar cells for one habit. */
public final class HabitStatsCalculator {

    /** Everything the detail screen shows as numbers. */
    public static final class Stats {
        public final int currentStreak;
        public final int bestStreak;
        /** Days on which the target was reached, ever. */
        public final int totalCompletions;
        /** Due days counted so far (today only once it is done). */
        public final int dueDays;
        /** Of those, how many were done. */
        public final int doneDueDays;

        public Stats(int currentStreak, int bestStreak, int totalCompletions, int dueDays, int doneDueDays) {
            this.currentStreak = currentStreak;
            this.bestStreak = bestStreak;
            this.totalCompletions = totalCompletions;
            this.dueDays = dueDays;
            this.doneDueDays = doneDueDays;
        }

        /** Percentage of due days that were done; 0 when nothing was due yet. */
        public int completionRate() {
            if (dueDays <= 0) {
                return 0;
            }
            return (doneDueDays * 100 + dueDays / 2) / dueDays;
        }
    }

    /** Done versus due days inside a period. */
    public static final class Progress {
        public final int done;
        public final int due;

        public Progress(int done, int due) {
            this.done = done;
            this.due = due;
        }

        public int percent() {
            return due <= 0 ? 0 : (done * 100 + due / 2) / due;
        }
    }

    /** One cell of the month calendar. A null date is padding before the first day. */
    public static final class CalendarCell {
        @Nullable public final LocalDate date;
        @NonNull public final DayState state;
        public final int count;

        public CalendarCell(@Nullable LocalDate date, @NonNull DayState state, int count) {
            this.date = date;
            this.state = state;
            this.count = count;
        }
    }

    private HabitStatsCalculator() {
    }

    /** Completion count per day for one habit, taken from the table-wide list. */
    @NonNull
    public static Map<Integer, Integer> countsFor(@NonNull List<HabitCompletionEntity> all, long habitId) {
        Map<Integer, Integer> counts = new HashMap<>();
        for (HabitCompletionEntity c : all) {
            if (c.habitId == habitId) {
                counts.put(c.date, c.count);
            }
        }
        return counts;
    }

    /** The same grouping for every habit at once (one pass over the completions). */
    @NonNull
    public static Map<Long, Map<Integer, Integer>> countsByHabit(@NonNull List<HabitCompletionEntity> all) {
        Map<Long, Map<Integer, Integer>> byHabit = new HashMap<>();
        for (HabitCompletionEntity c : all) {
            Map<Integer, Integer> counts = byHabit.get(c.habitId);
            if (counts == null) {
                counts = new HashMap<>();
                byHabit.put(c.habitId, counts);
            }
            counts.put(c.date, c.count);
        }
        return byHabit;
    }

    @NonNull
    public static DayState dayState(@NonNull HabitEntity habit, long day, int count, long today) {
        if (!HabitSchedule.isScheduledOn(habit, day)) {
            return DayState.NOT_SCHEDULED;
        }
        if (day > today) {
            return DayState.FUTURE;
        }
        if (HabitRules.isDone(habit, count)) {
            return DayState.DONE;
        }
        if (count > 0) {
            return DayState.PARTIAL;
        }
        return day == today ? DayState.PENDING : DayState.MISSED;
    }

    @NonNull
    public static Stats compute(@NonNull HabitEntity habit, @NonNull Map<Integer, Integer> counts, long today) {
        StreakCalculator.Streaks streaks = StreakCalculator.compute(habit, counts, today);
        Set<Integer> doneDays = new HashSet<>();
        for (Map.Entry<Integer, Integer> e : counts.entrySet()) {
            if (HabitRules.isDone(habit, e.getValue())) {
                doneDays.add(e.getKey());
            }
        }
        Progress overall = progress(habit, counts, habit.startDate, today, today);
        return new Stats(streaks.current, streaks.best, doneDays.size(), overall.due, overall.done);
    }

    /**
     * Done versus due days in {@code [from, to]}. Future days and a still-pending today are not counted,
     * so a morning check never lowers the percentage.
     */
    @NonNull
    public static Progress progress(@NonNull HabitEntity habit, @NonNull Map<Integer, Integer> counts,
                                    long from, long to, long today) {
        int done = 0;
        int due = 0;
        long last = Math.min(to, today);
        for (long day = Math.max(from, habit.startDate); day <= last; day++) {
            if (!HabitSchedule.isScheduledOn(habit, day)) {
                continue;
            }
            Integer count = counts.get((int) day);
            boolean isDone = count != null && HabitRules.isDone(habit, count);
            if (isDone) {
                done++;
                due++;
            } else if (day != today) {
                due++;
            }
        }
        return new Progress(done, due);
    }

    /** The last {@code n} days, oldest first, ending today. */
    @NonNull
    public static List<DayState> lastDays(@NonNull HabitEntity habit, @NonNull Map<Integer, Integer> counts,
                                          long today, int n) {
        List<DayState> states = new ArrayList<>();
        for (long day = today - n + 1; day <= today; day++) {
            Integer count = counts.get((int) day);
            states.add(dayState(habit, day, count == null ? 0 : count, today));
        }
        return states;
    }

    /** Done versus due days over the last seven days (the "weekly performance"). */
    @NonNull
    public static Progress weekProgress(@NonNull HabitEntity habit, @NonNull Map<Integer, Integer> counts, long today) {
        return progress(habit, counts, today - 6, today, today);
    }

    @NonNull
    public static Progress monthProgress(@NonNull HabitEntity habit, @NonNull Map<Integer, Integer> counts,
                                         @NonNull YearMonth month, long today) {
        return progress(habit, counts, month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay(), today);
    }

    /** Calendar grid for a month, Monday first, padded with empty cells before day 1. */
    @NonNull
    public static List<CalendarCell> monthCells(@NonNull HabitEntity habit, @NonNull Map<Integer, Integer> counts,
                                                @NonNull YearMonth month, long today) {
        List<CalendarCell> cells = new ArrayList<>();
        int padding = month.atDay(1).getDayOfWeek().getValue() - 1; // Monday = 0
        for (int i = 0; i < padding; i++) {
            cells.add(new CalendarCell(null, DayState.NOT_SCHEDULED, 0));
        }
        for (int d = 1; d <= month.lengthOfMonth(); d++) {
            LocalDate date = month.atDay(d);
            Integer count = counts.get((int) date.toEpochDay());
            int c = count == null ? 0 : count;
            cells.add(new CalendarCell(date, dayState(habit, date.toEpochDay(), c, today), c));
        }
        return cells;
    }
}
