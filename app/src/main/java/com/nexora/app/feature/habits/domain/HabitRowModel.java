package com.nexora.app.feature.habits.domain;

import androidx.annotation.NonNull;

import com.nexora.app.feature.habits.data.HabitEntity;

import java.util.List;

/** Everything one row of the habits list needs, computed once so the adapter does no logic. */
public final class HabitRowModel {

    @NonNull public final HabitEntity habit;
    /** Progress recorded today. */
    public final int todayCount;
    public final boolean scheduledToday;
    public final boolean doneToday;
    public final int currentStreak;
    /** The last seven days, oldest first, ending today. */
    @NonNull public final List<DayState> week;

    public HabitRowModel(@NonNull HabitEntity habit, int todayCount, boolean scheduledToday, boolean doneToday,
                         int currentStreak, @NonNull List<DayState> week) {
        this.habit = habit;
        this.todayCount = todayCount;
        this.scheduledToday = scheduledToday;
        this.doneToday = doneToday;
        this.currentStreak = currentStreak;
        this.week = week;
    }

    public boolean sameContent(@NonNull HabitRowModel o) {
        return habit.sameContent(o.habit)
                && todayCount == o.todayCount
                && scheduledToday == o.scheduledToday
                && doneToday == o.doneToday
                && currentStreak == o.currentStreak
                && week.equals(o.week);
    }
}
