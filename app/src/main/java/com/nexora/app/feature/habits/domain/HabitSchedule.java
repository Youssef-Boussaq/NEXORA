package com.nexora.app.feature.habits.domain;

import androidx.annotation.NonNull;

import com.nexora.app.feature.habits.data.HabitEntity;

import java.time.DayOfWeek;
import java.time.LocalDate;

/** Decides on which days a habit is due. Pure arithmetic on epoch days, so it is fast and exact. */
public final class HabitSchedule {

    /** Mask with every weekday set. */
    public static final int ALL_DAYS_MASK = 127;

    private HabitSchedule() {
    }

    /** Monday = 1, Tuesday = 2, … Sunday = 64. */
    public static int dayBit(@NonNull DayOfWeek day) {
        return 1 << (day.getValue() - 1);
    }

    /** Bit of the weekday of an epoch day (1970-01-01 was a Thursday). */
    public static int dayBit(long epochDay) {
        return 1 << (int) Math.floorMod(epochDay + 3, 7L);
    }

    public static boolean isScheduledOn(@NonNull HabitEntity habit, @NonNull LocalDate date) {
        return isScheduledOn(habit, date.toEpochDay());
    }

    public static boolean isScheduledOn(@NonNull HabitEntity habit, long epochDay) {
        if (epochDay < habit.startDate) {
            return false;
        }
        switch (habit.frequencyType) {
            case WEEKLY_DAYS:
                return (habit.daysOfWeekMask & dayBit(epochDay)) != 0;
            case INTERVAL:
                return habit.intervalDays > 0 && (epochDay - habit.startDate) % habit.intervalDays == 0;
            default:
                return true;
        }
    }
}
