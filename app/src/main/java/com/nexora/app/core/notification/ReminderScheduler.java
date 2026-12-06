package com.nexora.app.core.notification;

/**
 * Schedules the system alarm that shows a task reminder. This is the only abstraction over
 * AlarmManager, so repositories and tests never touch Android alarm APIs.
 */
public interface ReminderScheduler {

    /** Schedules (or replaces) the reminder for a task at the given absolute time. */
    void schedule(long taskId, long triggerAtMillis);

    /** Cancels the reminder for a task, if any. */
    void cancel(long taskId);
}
