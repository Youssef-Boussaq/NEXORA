package com.nexora.app.feature.habits.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Validates the habit form before it is saved. */
public final class HabitValidator {

    public static final int MAX_NAME_LENGTH = 60;
    public static final int MAX_DESCRIPTION_LENGTH = 300;
    public static final int MAX_UNIT_LENGTH = 20;
    public static final int MAX_INTERVAL_DAYS = 365;
    public static final int MAX_TARGET = 999;

    private HabitValidator() {
    }

    /**
     * @param intervalDays parsed "every N days" value, or null when it is empty or not a number
     * @param targetCount  parsed daily target, or null when invalid; ignored when no target is set
     */
    @NonNull
    public static HabitValidationResult validate(@Nullable String name, @Nullable String description,
                                                 @NonNull HabitFrequency frequency, int daysOfWeekMask,
                                                 @Nullable Integer intervalDays, boolean targetEnabled,
                                                 @Nullable Integer targetCount, @Nullable String targetUnit) {
        HabitValidationResult.NameError nameError = null;
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            nameError = HabitValidationResult.NameError.REQUIRED;
        } else if (trimmed.length() > MAX_NAME_LENGTH) {
            nameError = HabitValidationResult.NameError.TOO_LONG;
        }

        HabitValidationResult.DescriptionError descriptionError = null;
        if (description != null && description.trim().length() > MAX_DESCRIPTION_LENGTH) {
            descriptionError = HabitValidationResult.DescriptionError.TOO_LONG;
        }

        HabitValidationResult.ScheduleError scheduleError = null;
        if (frequency == HabitFrequency.WEEKLY_DAYS && (daysOfWeekMask & HabitSchedule.ALL_DAYS_MASK) == 0) {
            scheduleError = HabitValidationResult.ScheduleError.NO_WEEKDAYS;
        } else if (frequency == HabitFrequency.INTERVAL
                && (intervalDays == null || intervalDays < 1 || intervalDays > MAX_INTERVAL_DAYS)) {
            scheduleError = HabitValidationResult.ScheduleError.INTERVAL_INVALID;
        }

        HabitValidationResult.TargetError targetError = null;
        if (targetEnabled) {
            if (targetCount == null || targetCount < 1 || targetCount > MAX_TARGET) {
                targetError = HabitValidationResult.TargetError.INVALID;
            } else if (targetUnit != null && targetUnit.trim().length() > MAX_UNIT_LENGTH) {
                targetError = HabitValidationResult.TargetError.UNIT_TOO_LONG;
            }
        }
        return new HabitValidationResult(nameError, descriptionError, scheduleError, targetError);
    }
}
