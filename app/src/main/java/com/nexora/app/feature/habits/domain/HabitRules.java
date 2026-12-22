package com.nexora.app.feature.habits.domain;

import androidx.annotation.NonNull;

import com.nexora.app.feature.habits.data.HabitEntity;

import java.time.LocalDate;

/** Small rules about recording progress, shared by the screens and the repository. */
public final class HabitRules {

    /** Longest note on a check-in. */
    public static final int MAX_NOTE_LENGTH = 200;

    private HabitRules() {
    }

    /** A day counts as done when the count reaches the target. */
    public static boolean isDone(@NonNull HabitEntity habit, int count) {
        return count >= habit.targetCount;
    }

    /**
     * Progress can be recorded for an active habit on a day it is due, up to today.
     * (Clearing a record is always allowed, so history can be corrected after a schedule change.)
     */
    public static boolean canRecord(@NonNull HabitEntity habit, long epochDay, @NonNull LocalDate today) {
        return !habit.isArchived
                && epochDay <= today.toEpochDay()
                && HabitSchedule.isScheduledOn(habit, epochDay);
    }

    /**
     * What one tap on the check button does: add one until the target is reached, and once the day is
     * done a further tap undoes it. For a simple habit this is just done / not done.
     */
    public static int countAfterTap(@NonNull HabitEntity habit, int currentCount) {
        return currentCount >= habit.targetCount ? 0 : currentCount + 1;
    }

    /** Tapping a past day in the calendar either completes it fully or clears it. */
    public static int countAfterCalendarTap(@NonNull HabitEntity habit, int currentCount) {
        return currentCount >= habit.targetCount ? 0 : habit.targetCount;
    }
}
