package com.nexora.app.feature.habits.domain;

import static com.nexora.app.feature.habits.TestHabits.TODAY;
import static com.nexora.app.feature.habits.TestHabits.TODAY_EPOCH;
import static com.nexora.app.feature.habits.TestHabits.daily;
import static com.nexora.app.feature.habits.TestHabits.weekly;
import static com.nexora.app.feature.habits.TestHabits.withTarget;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.nexora.app.feature.habits.data.HabitEntity;

import org.junit.Test;

import java.time.DayOfWeek;

public class HabitValidatorAndRulesTest {

    private static String repeat(int length) {
        return new String(new char[length]).replace('\0', 'a');
    }

    private static HabitValidationResult validateDaily(String name) {
        return HabitValidator.validate(name, "", HabitFrequency.DAILY, 0, 1, false, 1, "");
    }

    // ---- validator

    @Test
    public void aValidDailyHabit_hasNoErrors() {
        assertTrue(validateDaily("Drink water").isValid());
    }

    @Test
    public void name_isRequiredAndLimited() {
        assertEquals(HabitValidationResult.NameError.REQUIRED, validateDaily("").name);
        assertEquals(HabitValidationResult.NameError.REQUIRED, validateDaily("   ").name);
        assertEquals(HabitValidationResult.NameError.REQUIRED, validateDaily(null).name);
        assertNull(validateDaily(repeat(60)).name);
        assertEquals(HabitValidationResult.NameError.TOO_LONG, validateDaily(repeat(61)).name);
    }

    @Test
    public void description_isOptionalButCapped() {
        assertNull(HabitValidator.validate("h", repeat(300), HabitFrequency.DAILY, 0, 1, false, 1, "").description);
        assertEquals(HabitValidationResult.DescriptionError.TOO_LONG,
                HabitValidator.validate("h", repeat(301), HabitFrequency.DAILY, 0, 1, false, 1, "").description);
    }

    @Test
    public void weeklyHabit_needsAtLeastOneWeekday() {
        assertEquals(HabitValidationResult.ScheduleError.NO_WEEKDAYS,
                HabitValidator.validate("h", "", HabitFrequency.WEEKLY_DAYS, 0, 1, false, 1, "").schedule);
        assertNull(HabitValidator.validate("h", "", HabitFrequency.WEEKLY_DAYS, 4, 1, false, 1, "").schedule);
    }

    @Test
    public void intervalHabit_needsAWholeNumberOfDaysFromOneTo365() {
        for (Integer bad : new Integer[]{null, 0, -3, 366}) {
            assertEquals("interval " + bad, HabitValidationResult.ScheduleError.INTERVAL_INVALID,
                    HabitValidator.validate("h", "", HabitFrequency.INTERVAL, 0, bad, false, 1, "").schedule);
        }
        assertNull(HabitValidator.validate("h", "", HabitFrequency.INTERVAL, 0, 1, false, 1, "").schedule);
        assertNull(HabitValidator.validate("h", "", HabitFrequency.INTERVAL, 0, 365, false, 1, "").schedule);
    }

    @Test
    public void scheduleFieldsAreIgnoredForOtherFrequencies() {
        // A leftover empty weekday mask or invalid interval must not block a daily habit.
        assertTrue(HabitValidator.validate("h", "", HabitFrequency.DAILY, 0, null, false, 1, "").isValid());
    }

    @Test
    public void target_whenEnabled_mustBeBetweenOneAndNineNineNine() {
        for (Integer bad : new Integer[]{null, 0, -1, 1000}) {
            assertEquals("target " + bad, HabitValidationResult.TargetError.INVALID,
                    HabitValidator.validate("h", "", HabitFrequency.DAILY, 0, 1, true, bad, "").target);
        }
        assertNull(HabitValidator.validate("h", "", HabitFrequency.DAILY, 0, 1, true, 8, "glasses").target);
        assertNull(HabitValidator.validate("h", "", HabitFrequency.DAILY, 0, 1, true, 999, "").target);
    }

    @Test
    public void target_unitIsLimitedTo20Characters_andIgnoredWhenTheTargetIsOff() {
        assertEquals(HabitValidationResult.TargetError.UNIT_TOO_LONG,
                HabitValidator.validate("h", "", HabitFrequency.DAILY, 0, 1, true, 2, repeat(21)).target);
        assertNull(HabitValidator.validate("h", "", HabitFrequency.DAILY, 0, 1, false, null, repeat(50)).target);
    }

    // ---- rules

    @Test
    public void isDone_whenTheCountReachesTheTarget() {
        HabitEntity h = withTarget(daily(1, "h", -1), 3);
        assertFalse(HabitRules.isDone(h, 2));
        assertTrue(HabitRules.isDone(h, 3));
        assertTrue(HabitRules.isDone(h, 4));
    }

    @Test
    public void countAfterTap_addsOneThenUndoesOnceDone() {
        HabitEntity simple = daily(1, "h", -1);
        assertEquals(1, HabitRules.countAfterTap(simple, 0));
        assertEquals(0, HabitRules.countAfterTap(simple, 1));

        HabitEntity counted = withTarget(daily(2, "h", -1), 3);
        assertEquals(1, HabitRules.countAfterTap(counted, 0));
        assertEquals(2, HabitRules.countAfterTap(counted, 1));
        assertEquals(3, HabitRules.countAfterTap(counted, 2));
        assertEquals(0, HabitRules.countAfterTap(counted, 3));
    }

    @Test
    public void countAfterCalendarTap_completesFullyOrClears() {
        HabitEntity counted = withTarget(daily(1, "h", -1), 5);
        assertEquals(5, HabitRules.countAfterCalendarTap(counted, 0));
        assertEquals(5, HabitRules.countAfterCalendarTap(counted, 2));
        assertEquals(0, HabitRules.countAfterCalendarTap(counted, 5));
    }

    @Test
    public void canRecord_onlyForActiveHabitsOnDueDaysUpToToday() {
        HabitEntity h = weekly(1, "h", -30, DayOfWeek.MONDAY, DayOfWeek.TUESDAY);
        assertTrue(HabitRules.canRecord(h, TODAY_EPOCH, TODAY));          // Monday, due
        assertFalse(HabitRules.canRecord(h, TODAY_EPOCH - 1, TODAY));     // Sunday, not due
        assertFalse(HabitRules.canRecord(h, TODAY_EPOCH + 1, TODAY));     // Tuesday but in the future
        assertTrue(HabitRules.canRecord(h, TODAY_EPOCH - 6, TODAY));      // last Tuesday
        assertFalse(HabitRules.canRecord(h, TODAY_EPOCH - 40, TODAY));    // before the start date
        h.isArchived = true;
        assertFalse(HabitRules.canRecord(h, TODAY_EPOCH, TODAY));         // archived
    }
}
