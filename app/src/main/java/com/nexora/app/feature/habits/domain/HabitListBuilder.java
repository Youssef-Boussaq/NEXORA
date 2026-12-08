package com.nexora.app.feature.habits.domain;

import androidx.annotation.NonNull;

import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitEntity;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Builds the habits list (sections and rows) and the Dashboard's habit summary. */
public final class HabitListBuilder {

    /** Today at a glance: how many habits are due and how many are done. */
    public static final class Summary {
        /** Active (not archived) habits. */
        public final int activeHabits;
        public final int dueToday;
        public final int doneToday;

        public Summary(int activeHabits, int dueToday, int doneToday) {
            this.activeHabits = activeHabits;
            this.dueToday = dueToday;
            this.doneToday = doneToday;
        }

        public int percent() {
            return dueToday <= 0 ? 0 : (doneToday * 100 + dueToday / 2) / dueToday;
        }
    }

    private HabitListBuilder() {
    }

    @NonNull
    public static List<HabitRowModel> rows(@NonNull List<HabitEntity> habits,
                                           @NonNull List<HabitCompletionEntity> completions,
                                           @NonNull LocalDate today) {
        Map<Long, Map<Integer, Integer>> byHabit = HabitStatsCalculator.countsByHabit(completions);
        long day = today.toEpochDay();
        List<HabitRowModel> rows = new ArrayList<>();
        for (HabitEntity habit : habits) {
            Map<Integer, Integer> counts = byHabit.get(habit.id);
            if (counts == null) {
                counts = Collections.emptyMap();
            }
            Integer todayCountBoxed = counts.get((int) day);
            int todayCount = todayCountBoxed == null ? 0 : todayCountBoxed;
            rows.add(new HabitRowModel(
                    habit,
                    todayCount,
                    HabitSchedule.isScheduledOn(habit, day),
                    HabitRules.isDone(habit, todayCount),
                    StreakCalculator.compute(habit, counts, day).current,
                    HabitStatsCalculator.lastDays(habit, counts, day, 7)));
        }
        return rows;
    }

    /** "Due today" first (unfinished before finished), then the other active habits, then archived ones. */
    @NonNull
    public static List<HabitListItem> build(@NonNull List<HabitEntity> habits,
                                            @NonNull List<HabitCompletionEntity> completions,
                                            @NonNull LocalDate today, boolean showArchived) {
        List<HabitRowModel> due = new ArrayList<>();
        List<HabitRowModel> other = new ArrayList<>();
        List<HabitRowModel> archived = new ArrayList<>();
        for (HabitRowModel row : rows(habits, completions, today)) {
            if (row.habit.isArchived) {
                archived.add(row);
            } else if (row.scheduledToday) {
                due.add(row);
            } else {
                other.add(row);
            }
        }
        Comparator<HabitRowModel> byName = (a, b) -> a.habit.name.compareToIgnoreCase(b.habit.name);
        due.sort((a, b) -> {
            int c = Boolean.compare(a.doneToday, b.doneToday);
            return c != 0 ? c : byName.compare(a, b);
        });
        other.sort(byName);
        archived.sort(byName);

        List<HabitListItem> items = new ArrayList<>();
        addSection(items, HabitListItem.Section.DUE_TODAY, due);
        addSection(items, HabitListItem.Section.OTHER, other);
        if (showArchived) {
            addSection(items, HabitListItem.Section.ARCHIVED, archived);
        }
        return items;
    }

    @NonNull
    public static Summary summary(@NonNull List<HabitEntity> habits, @NonNull List<HabitCompletionEntity> completions,
                                  @NonNull LocalDate today) {
        int active = 0, due = 0, done = 0;
        for (HabitRowModel row : rows(habits, completions, today)) {
            if (row.habit.isArchived) continue;
            active++;
            if (row.scheduledToday) {
                due++;
                if (row.doneToday) done++;
            }
        }
        return new Summary(active, due, done);
    }

    private static void addSection(List<HabitListItem> items, HabitListItem.Section section, List<HabitRowModel> rows) {
        if (rows.isEmpty()) {
            return;
        }
        items.add(HabitListItem.header(section));
        for (HabitRowModel row : rows) {
            items.add(HabitListItem.habit(section, row));
        }
    }
}
