package com.nexora.app.feature.tasks.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Field-level validation outcome for the task form. */
public final class TaskValidationResult {

    public enum TitleError { REQUIRED, TOO_LONG }
    public enum DescriptionError { TOO_LONG }
    public enum ReminderError { NEEDS_DATE, IN_PAST }
    public enum RecurrenceError { NEEDS_DATE, BAD_INTERVAL }

    @Nullable public final TitleError title;
    @Nullable public final DescriptionError description;
    @Nullable public final ReminderError reminder;
    @Nullable public final RecurrenceError recurrence;

    public TaskValidationResult(@Nullable TitleError title, @Nullable DescriptionError description,
                                @Nullable ReminderError reminder) {
        this(title, description, reminder, null);
    }

    public TaskValidationResult(@Nullable TitleError title, @Nullable DescriptionError description,
                                @Nullable ReminderError reminder, @Nullable RecurrenceError recurrence) {
        this.recurrence = recurrence;
        this.title = title;
        this.description = description;
        this.reminder = reminder;
    }

    @NonNull
    public static TaskValidationResult valid() {
        return new TaskValidationResult(null, null, null);
    }

    public boolean isValid() {
        return title == null && description == null && reminder == null && recurrence == null;
    }
}
