package com.nexora.app.core.notification;

/** Schedules the alarm that shows a habit reminder. The only abstraction over AlarmManager for habits. */
public interface HabitReminderScheduler {

    /** Schedules (or replaces) the reminder for a habit at the given absolute time. */
    void schedule(long habitId, long triggerAtMillis);

    /** Cancels the reminder for a habit, if any. */
    void cancel(long habitId);
}
