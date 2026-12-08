package com.nexora.app.feature.habits.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Field-level validation outcome for the habit form. */
public final class HabitValidationResult {

    public enum NameError { REQUIRED, TOO_LONG }
    public enum DescriptionError { TOO_LONG }
    public enum ScheduleError { NO_WEEKDAYS, INTERVAL_INVALID }
    public enum TargetError { INVALID, UNIT_TOO_LONG }

    @Nullable public final NameError name;
    @Nullable public final DescriptionError description;
    @Nullable public final ScheduleError schedule;
    @Nullable public final TargetError target;

    public HabitValidationResult(@Nullable NameError name, @Nullable DescriptionError description,
                                 @Nullable ScheduleError schedule, @Nullable TargetError target) {
        this.name = name;
        this.description = description;
        this.schedule = schedule;
        this.target = target;
    }

    @NonNull
    public static HabitValidationResult valid() {
        return new HabitValidationResult(null, null, null, null);
    }

    public boolean isValid() {
        return name == null && description == null && schedule == null && target == null;
    }
}
