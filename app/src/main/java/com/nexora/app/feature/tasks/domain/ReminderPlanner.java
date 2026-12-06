package com.nexora.app.feature.tasks.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.time.ZoneId;

/** Converts between "due date + start time + offset" and an absolute reminder instant. */
public final class ReminderPlanner {

    /** Reminders for tasks without a start time are based on 09:00. */
    public static final int DEFAULT_TIME_MINUTES = 9 * 60;

    private ReminderPlanner() {
    }

    public static long computeReminderAt(int dueEpochDay, @Nullable Integer startMinutes,
                                         @NonNull ReminderOffset offset, @NonNull ZoneId zone) {
        return baseMillis(dueEpochDay, startMinutes, zone) - offset.minutes() * 60_000L;
    }

    /** Finds the offset that produced {@code reminderAt}; falls back to {@link ReminderOffset#AT_TIME}. */
    @NonNull
    public static ReminderOffset inferOffset(int dueEpochDay, @Nullable Integer startMinutes,
                                             long reminderAt, @NonNull ZoneId zone) {
        long diffMinutes = (baseMillis(dueEpochDay, startMinutes, zone) - reminderAt) / 60_000L;
        for (ReminderOffset offset : ReminderOffset.values()) {
            if (offset.minutes() == diffMinutes) {
                return offset;
            }
        }
        return ReminderOffset.AT_TIME;
    }

    private static long baseMillis(int dueEpochDay, @Nullable Integer startMinutes, ZoneId zone) {
        int minutes = startMinutes == null ? DEFAULT_TIME_MINUTES : startMinutes;
        return LocalDate.ofEpochDay(dueEpochDay)
                .atTime(minutes / 60, minutes % 60)
                .atZone(zone)
                .toInstant()
                .toEpochMilli();
    }
}
