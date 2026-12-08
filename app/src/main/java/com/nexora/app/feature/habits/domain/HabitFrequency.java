package com.nexora.app.feature.habits.domain;

/** How often a habit is due. */
public enum HabitFrequency {
    /** Every day from the start date. */
    DAILY,
    /** On chosen weekdays (a bit mask, Monday = 1 … Sunday = 64). */
    WEEKLY_DAYS,
    /** Every N days counted from the start date (the "custom schedule"). */
    INTERVAL
}
