package com.nexora.app.feature.tasks.domain;

import androidx.annotation.NonNull;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * When a repeating task comes back. A repeating task is not a series object: completing it creates the next
 * task. The next date is the first one in the pattern that is after both the old due date and today, so a task
 * finished late does not leave a pile of missed copies, and one finished early still moves on.
 */
public final class RecurrenceRules {

    public static final int MIN_INTERVAL = 2;
    public static final int MAX_INTERVAL = 365;
    private static final int MAX_STEPS = 20_000;

    private RecurrenceRules() {
    }

    /** Only "every N days" has a number to check. */
    public static boolean isValidInterval(@NonNull RecurrenceType type, int interval) {
        return type != RecurrenceType.EVERY_N_DAYS || (interval >= MIN_INTERVAL && interval <= MAX_INTERVAL);
    }

    /**
     * The date that follows {@code from} in the pattern.
     *
     * @param anchorDay day of the month a MONTHLY task started on (0 = use the day of {@code from}); it keeps a
     *                  task from the 31st on the 28th for ever after one short month
     */
    @NonNull
    public static LocalDate step(@NonNull RecurrenceType type, int interval, int anchorDay, @NonNull LocalDate from) {
        switch (type) {
            case DAILY:
                return from.plusDays(1);
            case WEEKDAYS: {
                LocalDate next = from.plusDays(1);
                while (next.getDayOfWeek() == DayOfWeek.SATURDAY || next.getDayOfWeek() == DayOfWeek.SUNDAY) {
                    next = next.plusDays(1);
                }
                return next;
            }
            case WEEKLY:
                return from.plusWeeks(1);
            case MONTHLY: {
                YearMonth month = YearMonth.from(from).plusMonths(1);
                int wanted = anchorDay > 0 ? anchorDay : from.getDayOfMonth();
                return month.atDay(Math.min(wanted, month.lengthOfMonth()));
            }
            case EVERY_N_DAYS:
                return from.plusDays(Math.max(MIN_INTERVAL, interval));
            default:
                throw new IllegalArgumentException("Not a repeating task");
        }
    }

    /** The due date of the next task when this one was completed on {@code today}. */
    @NonNull
    public static LocalDate nextAfterCompletion(@NonNull RecurrenceType type, int interval, int anchorDay,
                                                @NonNull LocalDate due, @NonNull LocalDate today) {
        LocalDate after = due.isAfter(today) ? due : today;
        LocalDate next = step(type, interval, anchorDay, due);
        int steps = 0;
        while (!next.isAfter(after) && steps++ < MAX_STEPS) {
            next = step(type, interval, anchorDay, next);
        }
        return next;
    }
}
