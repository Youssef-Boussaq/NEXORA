package com.nexora.app.feature.tasks.domain;

/** How often a task comes back after it is completed. */
public enum RecurrenceType {
    NONE,
    DAILY,
    /** Monday to Friday. */
    WEEKDAYS,
    WEEKLY,
    MONTHLY,
    /** Every N days, N between {@link RecurrenceRules#MIN_INTERVAL} and {@link RecurrenceRules#MAX_INTERVAL}. */
    EVERY_N_DAYS;

    public boolean isRepeating() {
        return this != NONE;
    }
}
