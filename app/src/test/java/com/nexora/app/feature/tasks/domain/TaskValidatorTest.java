package com.nexora.app.feature.tasks.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TaskValidatorTest {

    private static final long NOW = 1_000_000L;

    private static TaskValidationResult validate(String title, String description, Integer dueDate,
                                                 boolean reminderRequested, Long reminderAt) {
        return TaskValidator.validate(title, description, dueDate, reminderRequested, reminderAt, NOW);
    }

    private static String repeat(int length) {
        return new String(new char[length]).replace('\0', 'a');
    }

    @Test
    public void validTask_hasNoErrors() {
        assertTrue(validate("Buy milk", "", 100, false, null).isValid());
    }

    @Test
    public void title_isRequired() {
        assertEquals(TaskValidationResult.TitleError.REQUIRED, validate("", "", 1, false, null).title);
        assertEquals(TaskValidationResult.TitleError.REQUIRED, validate("   ", "", 1, false, null).title);
        assertEquals(TaskValidationResult.TitleError.REQUIRED, validate(null, "", 1, false, null).title);
    }

    @Test
    public void title_maximumLengthIsAllowedButNotMore() {
        assertNull(validate(repeat(100), "", 1, false, null).title);
        assertEquals(TaskValidationResult.TitleError.TOO_LONG, validate(repeat(101), "", 1, false, null).title);
    }

    @Test
    public void title_isTrimmedBeforeMeasuring() {
        assertNull(validate("  " + repeat(100) + "  ", "", 1, false, null).title);
    }

    @Test
    public void description_isOptionalButCapped() {
        assertNull(validate("t", null, 1, false, null).description);
        assertNull(validate("t", repeat(500), 1, false, null).description);
        assertEquals(TaskValidationResult.DescriptionError.TOO_LONG,
                validate("t", repeat(501), 1, false, null).description);
    }

    @Test
    public void reminder_withoutDueDate_isRejected() {
        assertEquals(TaskValidationResult.ReminderError.NEEDS_DATE,
                validate("t", "", null, true, NOW + 10).reminder);
    }

    @Test
    public void reminder_inThePast_isRejected() {
        assertEquals(TaskValidationResult.ReminderError.IN_PAST, validate("t", "", 1, true, NOW - 1).reminder);
        assertEquals(TaskValidationResult.ReminderError.IN_PAST, validate("t", "", 1, true, NOW).reminder);
    }

    @Test
    public void reminder_inTheFuture_isAccepted() {
        assertNull(validate("t", "", 1, true, NOW + 1).reminder);
    }

    @Test
    public void reminder_notRequested_isNotChecked() {
        // An unchanged old reminder must not block unrelated edits.
        assertNull(validate("t", "", 1, false, NOW - 5_000).reminder);
    }

    @Test
    public void multipleErrors_areAllReported() {
        TaskValidationResult r = validate("", repeat(501), null, true, null);
        assertEquals(TaskValidationResult.TitleError.REQUIRED, r.title);
        assertEquals(TaskValidationResult.DescriptionError.TOO_LONG, r.description);
        assertEquals(TaskValidationResult.ReminderError.NEEDS_DATE, r.reminder);
    }
}
