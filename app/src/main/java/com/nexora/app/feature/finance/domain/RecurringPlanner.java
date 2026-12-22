package com.nexora.app.feature.finance.domain;

import androidx.annotation.NonNull;

import com.nexora.app.feature.finance.data.RecurringEntity;
import com.nexora.app.feature.tasks.domain.RecurrenceRules;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Works out what a repeating transaction must create today, and when it is due next. */
public final class RecurringPlanner {

    /** A phone left off for a very long time catches up this many occurrences at most. */
    public static final int MAX_CATCH_UP = 60;

    /** The days to post (oldest first) and the due date that follows them. */
    public static final class Plan {
        @NonNull public final List<LocalDate> datesToPost;
        public final int nextDate;

        Plan(@NonNull List<LocalDate> datesToPost, int nextDate) {
            this.datesToPost = datesToPost;
            this.nextDate = nextDate;
        }
    }

    private RecurringPlanner() {
    }

    /** Every occurrence from {@code nextDate} up to and including today. */
    @NonNull
    public static Plan plan(@NonNull RecurringEntity item, @NonNull LocalDate today) {
        List<LocalDate> due = new ArrayList<>();
        LocalDate next = LocalDate.ofEpochDay(item.nextDate);
        int anchor = item.anchorDay > 0 ? item.anchorDay : next.getDayOfMonth();
        while (!next.isAfter(today) && due.size() < MAX_CATCH_UP) {
            due.add(next);
            next = RecurrenceRules.step(item.recurrenceType, item.recurrenceInterval, anchor, next);
        }
        return new Plan(due, (int) next.toEpochDay());
    }

    /** When a paused item is switched on again it must not post everything it missed: skip to the first date from today. */
    public static int firstDateFrom(@NonNull RecurringEntity item, @NonNull LocalDate today) {
        LocalDate next = LocalDate.ofEpochDay(item.nextDate);
        int anchor = item.anchorDay > 0 ? item.anchorDay : next.getDayOfMonth();
        int guard = 0;
        while (next.isBefore(today) && guard++ < 20_000) {
            next = RecurrenceRules.step(item.recurrenceType, item.recurrenceInterval, anchor, next);
        }
        return (int) next.toEpochDay();
    }

    /** True when the reminder for the item's next due date should be sent now (and was not sent yet). */
    public static boolean reminderDue(@NonNull RecurringEntity item, @NonNull LocalDate today) {
        if (item.remindDaysBefore <= 0 || !item.isActive) {
            return false;
        }
        long daysLeft = item.nextDate - today.toEpochDay();
        return daysLeft >= 0 && daysLeft <= item.remindDaysBefore && item.lastRemindedFor != item.nextDate;
    }
}
