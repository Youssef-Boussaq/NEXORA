package com.nexora.app.feature.tasks.domain;

/** How long before the task's start the reminder fires. */
public enum ReminderOffset {
    AT_TIME(0),
    MINUTES_15(15),
    HOUR_1(60),
    DAY_1(24 * 60);

    private final int minutes;

    ReminderOffset(int minutes) {
        this.minutes = minutes;
    }

    public int minutes() {
        return minutes;
    }
}
