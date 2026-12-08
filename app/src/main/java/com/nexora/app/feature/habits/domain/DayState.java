package com.nexora.app.feature.habits.domain;

/** How one calendar day looks for one habit. */
public enum DayState {
    /** Before the start date, or the habit is not due that day. */
    NOT_SCHEDULED,
    /** Due and the target was reached. */
    DONE,
    /** Due, some progress, target not reached. */
    PARTIAL,
    /** Due in the past and not done. */
    MISSED,
    /** Due today and not done yet (it can still be done, so it breaks nothing). */
    PENDING,
    /** Due in the future. */
    FUTURE
}
