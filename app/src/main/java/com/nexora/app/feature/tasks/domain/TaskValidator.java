package com.nexora.app.feature.tasks.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Validates the task form before it is saved. */
public final class TaskValidator {

    public static final int MAX_TITLE_LENGTH = 100;
    public static final int MAX_DESCRIPTION_LENGTH = 500;

    private TaskValidator() {
    }

    /**
     * @param reminderRequested true when a NEW or CHANGED reminder must be checked. Pass false for an
     *                          unchanged existing reminder, so editing other fields of an old task
     *                          is never blocked by a reminder time that has since passed.
     * @param reminderAt        absolute reminder time, or null when none
     */
    @NonNull
    public static TaskValidationResult validate(@Nullable String title, @Nullable String description,
                                                @Nullable Integer dueDate, boolean reminderRequested,
                                                @Nullable Long reminderAt, long nowMillis) {
        return validate(title, description, dueDate, reminderRequested, reminderAt, nowMillis,
                RecurrenceType.NONE, 1);
    }

    /** As above, and a repeating task needs a date and (for "every N days") a sensible N. */
    @NonNull
    public static TaskValidationResult validate(@Nullable String title, @Nullable String description,
                                                @Nullable Integer dueDate, boolean reminderRequested,
                                                @Nullable Long reminderAt, long nowMillis,
                                                @NonNull RecurrenceType recurrence, int interval) {
        TaskValidationResult.TitleError titleError = null;
        String trimmedTitle = title == null ? "" : title.trim();
        if (trimmedTitle.isEmpty()) {
            titleError = TaskValidationResult.TitleError.REQUIRED;
        } else if (trimmedTitle.length() > MAX_TITLE_LENGTH) {
            titleError = TaskValidationResult.TitleError.TOO_LONG;
        }

        TaskValidationResult.DescriptionError descriptionError = null;
        if (description != null && description.trim().length() > MAX_DESCRIPTION_LENGTH) {
            descriptionError = TaskValidationResult.DescriptionError.TOO_LONG;
        }

        TaskValidationResult.ReminderError reminderError = null;
        if (reminderRequested) {
            if (dueDate == null) {
                reminderError = TaskValidationResult.ReminderError.NEEDS_DATE;
            } else if (reminderAt == null || reminderAt <= nowMillis) {
                reminderError = TaskValidationResult.ReminderError.IN_PAST;
            }
        }
        TaskValidationResult.RecurrenceError recurrenceError = null;
        if (recurrence.isRepeating()) {
            if (dueDate == null) {
                recurrenceError = TaskValidationResult.RecurrenceError.NEEDS_DATE;
            } else if (!RecurrenceRules.isValidInterval(recurrence, interval)) {
                recurrenceError = TaskValidationResult.RecurrenceError.BAD_INTERVAL;
            }
        }
        return new TaskValidationResult(titleError, descriptionError, reminderError, recurrenceError);
    }
}
