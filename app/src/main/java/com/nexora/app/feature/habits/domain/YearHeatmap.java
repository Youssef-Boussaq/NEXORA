package com.nexora.app.feature.habits.domain;

import androidx.annotation.NonNull;

import com.nexora.app.feature.habits.data.HabitEntity;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;

/**
 * The year view of one habit: 53 weeks (columns, Monday first) ending with the current week, 7 days each.
 * Every cell says how that day went, using the same rules as the calendar and the streaks.
 */
public final class YearHeatmap {

    public static final int WEEKS = 53;

    /** One day of the grid. */
    public static final class Cell {
        @NonNull public final LocalDate date;
        @NonNull public final DayState state;
        public final int count;

        Cell(@NonNull LocalDate date, @NonNull DayState state, int count) {
            this.date = date;
            this.state = state;
            this.count = count;
        }
    }

    private YearHeatmap() {
    }

    /** {@code grid[week][weekday]}, oldest week first, Monday = 0. Days after today are FUTURE or NOT_SCHEDULED. */
    @NonNull
    public static Cell[][] build(@NonNull HabitEntity habit, @NonNull Map<Integer, Integer> counts,
                                 @NonNull LocalDate today) {
        LocalDate lastMonday = today.with(DayOfWeek.MONDAY);
        LocalDate firstMonday = lastMonday.minusWeeks(WEEKS - 1);
        Cell[][] grid = new Cell[WEEKS][7];
        for (int week = 0; week < WEEKS; week++) {
            for (int day = 0; day < 7; day++) {
                LocalDate date = firstMonday.plusWeeks(week).plusDays(day);
                Integer count = counts.get((int) date.toEpochDay());
                int value = count == null ? 0 : count;
                grid[week][day] = new Cell(date,
                        HabitStatsCalculator.dayState(habit, date.toEpochDay(), value, today.toEpochDay()), value);
            }
        }
        return grid;
    }
}
