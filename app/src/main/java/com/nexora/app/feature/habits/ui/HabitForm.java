package com.nexora.app.feature.habits.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.feature.habits.domain.HabitCategory;
import com.nexora.app.feature.habits.domain.HabitFrequency;

/** The values currently in the habit editor. The ViewModel publishes copies, never this instance. */
public final class HabitForm {

    /** Monday to Friday, a sensible starting point when "specific days" is chosen. */
    public static final int DEFAULT_WEEKDAYS_MASK = 31;

    @NonNull public String name = "";
    @NonNull public String description = "";
    @NonNull public HabitCategory category = HabitCategory.PERSONAL;
    @NonNull public HabitFrequency frequency = HabitFrequency.DAILY;
    public int daysMask = DEFAULT_WEEKDAYS_MASK;
    /** Null when the field is empty or not a number. */
    @Nullable public Integer intervalDays = 2;
    public boolean targetEnabled;
    /** Null when the field is empty or not a number. */
    @Nullable public Integer targetCount = 1;
    @NonNull public String targetUnit = "";
    public int startDate;
    public boolean reminderEnabled;
    /** Minutes since midnight. */
    public int reminderTime = 20 * 60;

    @NonNull
    public HabitForm copy() {
        HabitForm c = new HabitForm();
        c.name = name;
        c.description = description;
        c.category = category;
        c.frequency = frequency;
        c.daysMask = daysMask;
        c.intervalDays = intervalDays;
        c.targetEnabled = targetEnabled;
        c.targetCount = targetCount;
        c.targetUnit = targetUnit;
        c.startDate = startDate;
        c.reminderEnabled = reminderEnabled;
        c.reminderTime = reminderTime;
        return c;
    }
}
