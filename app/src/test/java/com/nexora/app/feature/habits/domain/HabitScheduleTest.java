package com.nexora.app.feature.habits.domain;

import static com.nexora.app.feature.habits.TestHabits.TODAY;
import static com.nexora.app.feature.habits.TestHabits.TODAY_EPOCH;
import static com.nexora.app.feature.habits.TestHabits.daily;
import static com.nexora.app.feature.habits.TestHabits.interval;
import static com.nexora.app.feature.habits.TestHabits.weekly;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.nexora.app.feature.habits.data.HabitEntity;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;

public class HabitScheduleTest {

    @Test
    public void dayBit_mapsMondayToSundayToPowersOfTwo() {
        assertEquals(1, HabitSchedule.dayBit(DayOfWeek.MONDAY));
        assertEquals(2, HabitSchedule.dayBit(DayOfWeek.TUESDAY));
        assertEquals(4, HabitSchedule.dayBit(DayOfWeek.WEDNESDAY));
        assertEquals(8, HabitSchedule.dayBit(DayOfWeek.THURSDAY));
        assertEquals(16, HabitSchedule.dayBit(DayOfWeek.FRIDAY));
        assertEquals(32, HabitSchedule.dayBit(DayOfWeek.SATURDAY));
        assertEquals(64, HabitSchedule.dayBit(DayOfWeek.SUNDAY));
    }

    @Test
    public void dayBit_fromEpochDay_matchesTheCalendarForManyDates() {
        // 1970-01-01 (epoch day 0) was a Thursday; check a long stretch against java.time.
        for (long day = -400; day <= 800; day++) {
            DayOfWeek expected = LocalDate.ofEpochDay(day).getDayOfWeek();
            assertEquals("epoch day " + day, HabitSchedule.dayBit(expected), HabitSchedule.dayBit(day));
        }
        assertEquals(8, HabitSchedule.dayBit(0L));
    }

    @Test
    public void daily_isDueEveryDayFromTheStartDate() {
        HabitEntity h = daily(1, "h", -5);
        assertFalse(HabitSchedule.isScheduledOn(h, TODAY_EPOCH - 6));
        assertTrue(HabitSchedule.isScheduledOn(h, TODAY_EPOCH - 5));
        assertTrue(HabitSchedule.isScheduledOn(h, TODAY_EPOCH));
        assertTrue(HabitSchedule.isScheduledOn(h, TODAY_EPOCH + 100));
    }

    @Test
    public void weekly_isDueOnlyOnTheChosenWeekdays() {
        HabitEntity h = weekly(1, "h", -30, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);
        assertTrue(HabitSchedule.isScheduledOn(h, TODAY));                 // Monday 16th
        assertFalse(HabitSchedule.isScheduledOn(h, TODAY.plusDays(1)));    // Tuesday
        assertTrue(HabitSchedule.isScheduledOn(h, TODAY.plusDays(2)));     // Wednesday
        assertFalse(HabitSchedule.isScheduledOn(h, TODAY.plusDays(3)));    // Thursday
        assertTrue(HabitSchedule.isScheduledOn(h, TODAY.plusDays(4)));     // Friday
        assertFalse(HabitSchedule.isScheduledOn(h, TODAY.plusDays(5)));    // Saturday
        assertFalse(HabitSchedule.isScheduledOn(h, TODAY.plusDays(6)));    // Sunday
    }

    @Test
    public void weekly_withAllDaysBehavesLikeDaily() {
        HabitEntity h = weekly(1, "h", -10, DayOfWeek.values());
        assertEquals(HabitSchedule.ALL_DAYS_MASK, h.daysOfWeekMask);
        for (int i = 0; i < 14; i++) {
            assertTrue(HabitSchedule.isScheduledOn(h, TODAY.plusDays(i)));
        }
    }

    @Test
    public void weekly_isNotDueBeforeTheStartDateEvenOnAMatchingWeekday() {
        HabitEntity h = weekly(1, "h", 0, DayOfWeek.MONDAY);  // starts today, a Monday
        assertFalse(HabitSchedule.isScheduledOn(h, TODAY.minusDays(7)));
        assertTrue(HabitSchedule.isScheduledOn(h, TODAY));
        assertTrue(HabitSchedule.isScheduledOn(h, TODAY.plusDays(7)));
    }

    @Test
    public void interval_isDueEveryNDaysCountedFromTheStartDate() {
        HabitEntity h = interval(1, "h", -6, 3);
        assertTrue(HabitSchedule.isScheduledOn(h, TODAY_EPOCH - 6));
        assertFalse(HabitSchedule.isScheduledOn(h, TODAY_EPOCH - 5));
        assertFalse(HabitSchedule.isScheduledOn(h, TODAY_EPOCH - 4));
        assertTrue(HabitSchedule.isScheduledOn(h, TODAY_EPOCH - 3));
        assertTrue(HabitSchedule.isScheduledOn(h, TODAY_EPOCH));
        assertFalse(HabitSchedule.isScheduledOn(h, TODAY_EPOCH + 1));
        assertTrue(HabitSchedule.isScheduledOn(h, TODAY_EPOCH + 3));
    }

    @Test
    public void interval_ofOneDayIsEveryDay_andZeroNeverCrashes() {
        assertTrue(HabitSchedule.isScheduledOn(interval(1, "h", -3, 1), TODAY_EPOCH));
        assertFalse(HabitSchedule.isScheduledOn(interval(1, "h", -3, 0), TODAY_EPOCH)); // invalid data: never due
    }
}
