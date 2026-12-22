package com.nexora.app.feature.habits.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.feature.habits.data.HabitEntity;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** When a habit's reminder rings next, and whether it should ring at all. */
public final class HabitReminderPlanner {

    /** Far enough for "every N days" habits; a habit due less often than this has no reminder planned. */
    private static final int LOOK_AHEAD_DAYS = 800;

    private HabitReminderPlanner() {
    }

    /**
     * The first moment after {@code nowMillis} that is a due day at the habit's reminder time, or null when
     * the habit has no reminder or is archived. Reminders only ever ring on days the habit is due.
     */
    @Nullable
    public static Long nextReminderAt(@NonNull HabitEntity habit, long nowMillis, @NonNull ZoneId zone) {
        if (habit.reminderTime == null || habit.isArchived) {
            return null;
        }
        LocalDate first = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate();
        int minutes = habit.reminderTime;
        for (int i = 0; i < LOOK_AHEAD_DAYS; i++) {
            LocalDate day = first.plusDays(i);
            if (!HabitSchedule.isScheduledOn(habit, day)) {
                continue;
            }
            long at = day.atTime(minutes / 60, minutes % 60).atZone(zone).toInstant().toEpochMilli();
            if (at > nowMillis) {
                return at;
            }
        }
        return null;
    }

    /** A reminder rings only for an active habit that is due today and not yet done today. */
    public static boolean shouldNotify(@NonNull HabitEntity habit, @NonNull LocalDate today, int todayCount) {
        return !habit.isArchived
                && HabitSchedule.isScheduledOn(habit, today)
                && !HabitRules.isDone(habit, todayCount);
    }
}
