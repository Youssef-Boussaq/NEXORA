package com.nexora.app.feature.habits.domain;

import static com.nexora.app.feature.habits.TestHabits.TODAY;
import static com.nexora.app.feature.habits.TestHabits.TODAY_EPOCH;
import static com.nexora.app.feature.habits.TestHabits.completion;
import static com.nexora.app.feature.habits.TestHabits.daily;
import static com.nexora.app.feature.habits.TestHabits.done;
import static com.nexora.app.feature.habits.TestHabits.weekly;
import static com.nexora.app.feature.habits.TestHabits.withTarget;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitEntity;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class HabitStatsCalculatorTest {

    @Test
    public void dayState_coversEveryCase() {
        HabitEntity h = withTarget(weekly(1, "h", -10, DayOfWeek.MONDAY, DayOfWeek.TUESDAY), 4);
        // Today is Monday (due), yesterday Sunday (not due), tomorrow Tuesday (due, future).
        assertEquals(DayState.NOT_SCHEDULED, HabitStatsCalculator.dayState(h, TODAY_EPOCH - 1, 0, TODAY_EPOCH));
        assertEquals(DayState.PENDING, HabitStatsCalculator.dayState(h, TODAY_EPOCH, 0, TODAY_EPOCH));
        assertEquals(DayState.PARTIAL, HabitStatsCalculator.dayState(h, TODAY_EPOCH, 2, TODAY_EPOCH));
        assertEquals(DayState.DONE, HabitStatsCalculator.dayState(h, TODAY_EPOCH, 4, TODAY_EPOCH));
        assertEquals(DayState.FUTURE, HabitStatsCalculator.dayState(h, TODAY_EPOCH + 1, 0, TODAY_EPOCH));
        assertEquals(DayState.MISSED, HabitStatsCalculator.dayState(h, TODAY_EPOCH - 6, 0, TODAY_EPOCH)); // Tuesday 10th
        assertEquals(DayState.PARTIAL, HabitStatsCalculator.dayState(h, TODAY_EPOCH - 6, 1, TODAY_EPOCH));
    }

    @Test
    public void dayState_beforeTheStartDate_isNotScheduled() {
        assertEquals(DayState.NOT_SCHEDULED,
                HabitStatsCalculator.dayState(daily(1, "h", -2), TODAY_EPOCH - 3, 1, TODAY_EPOCH));
    }

    @Test
    public void compute_countsTotalsAndRate() {
        HabitEntity h = daily(1, "h", -9); // 10 due days including today
        Map<Integer, Integer> counts = done(-9, -8, -7, -6, -5, -4, -3, -2, -1); // 9 done, today pending
        HabitStatsCalculator.Stats s = HabitStatsCalculator.compute(h, counts, TODAY_EPOCH);
        assertEquals(9, s.totalCompletions);
        assertEquals(9, s.dueDays);       // today is pending, so it is not counted yet
        assertEquals(9, s.doneDueDays);
        assertEquals(100, s.completionRate());
        assertEquals(9, s.currentStreak);
        assertEquals(9, s.bestStreak);
    }

    @Test
    public void compute_aPendingToday_neverLowersTheRate_butADoneTodayCounts() {
        HabitEntity h = daily(1, "h", -3);
        Map<Integer, Integer> counts = done(-3, -1);       // 2 of 3 past days
        assertEquals(67, HabitStatsCalculator.compute(h, counts, TODAY_EPOCH).completionRate());
        counts = done(-3, -1, 0);                          // today done -> 3 of 4
        assertEquals(75, HabitStatsCalculator.compute(h, counts, TODAY_EPOCH).completionRate());
    }

    @Test
    public void compute_withoutHistory_hasAZeroRateNotAnError() {
        HabitStatsCalculator.Stats s = HabitStatsCalculator.compute(daily(1, "h", 0), done(), TODAY_EPOCH);
        assertEquals(0, s.dueDays);
        assertEquals(0, s.completionRate());
    }

    @Test
    public void compute_totalCompletionsKeepsDaysThatAreNoLongerDue() {
        HabitEntity h = weekly(1, "h", -30, DayOfWeek.MONDAY);
        HabitStatsCalculator.Stats s = HabitStatsCalculator.compute(h, done(-7, -6, -5, 0), TODAY_EPOCH);
        assertEquals(4, s.totalCompletions);     // history is preserved
        assertEquals(2, s.currentStreak);        // but only Mondays count towards streaks
    }

    @Test
    public void compute_targetHabit_onlyFullDaysCount() {
        HabitEntity h = withTarget(daily(1, "h", -2), 3);
        Map<Integer, Integer> counts = new java.util.HashMap<>();
        counts.put((int) (TODAY_EPOCH - 2), 3);
        counts.put((int) (TODAY_EPOCH - 1), 2);
        HabitStatsCalculator.Stats s = HabitStatsCalculator.compute(h, counts, TODAY_EPOCH);
        assertEquals(1, s.totalCompletions);
        assertEquals(1, s.doneDueDays);
        assertEquals(2, s.dueDays);
    }

    @Test
    public void weekProgress_looksAtTheLastSevenDays() {
        HabitEntity h = daily(1, "h", -30);
        HabitStatsCalculator.Progress p = HabitStatsCalculator.weekProgress(h, done(-6, -5, -3, -1, 0), TODAY_EPOCH);
        assertEquals(5, p.done);
        assertEquals(7, p.due);
        assertEquals(71, p.percent());
    }

    @Test
    public void weekProgress_forARecentHabit_countsOnlyDaysSinceTheStart() {
        HabitStatsCalculator.Progress p = HabitStatsCalculator.weekProgress(daily(1, "h", -2), done(-2, -1), TODAY_EPOCH);
        assertEquals(2, p.done);
        assertEquals(2, p.due); // days -2, -1; today is pending
    }

    @Test
    public void monthProgress_countsDueDaysInThatMonthUpToToday() {
        HabitEntity h = daily(1, "h", -30);
        // March 2026, today is the 16th. Done on the 1st, 2nd and 3rd.
        Map<Integer, Integer> counts = done(-15, -14, -13);
        HabitStatsCalculator.Progress p = HabitStatsCalculator.monthProgress(h, counts, YearMonth.of(2026, 3), TODAY_EPOCH);
        assertEquals(3, p.done);
        assertEquals(15, p.due); // 1st..15th; today (16th) is pending and not counted
    }

    @Test
    public void monthProgress_ofAnEarlierMonth_countsTheWholeMonth() {
        HabitEntity h = daily(1, "h", -60);
        HabitStatsCalculator.Progress p = HabitStatsCalculator.monthProgress(h, done(), YearMonth.of(2026, 2), TODAY_EPOCH);
        assertEquals(28, p.due);
        assertEquals(0, p.done);
    }

    @Test
    public void monthProgress_ofAFutureMonth_isEmpty() {
        HabitStatsCalculator.Progress p = HabitStatsCalculator.monthProgress(
                daily(1, "h", -5), done(), YearMonth.of(2026, 5), TODAY_EPOCH);
        assertEquals(0, p.due);
        assertEquals(0, p.percent());
    }

    @Test
    public void lastDays_isOldestFirstAndEndsToday() {
        HabitEntity h = daily(1, "h", -30);
        List<DayState> days = HabitStatsCalculator.lastDays(h, done(-5, -1), TODAY_EPOCH, 7);
        assertEquals(Arrays.asList(
                DayState.MISSED,  // -6
                DayState.DONE,    // -5
                DayState.MISSED,  // -4
                DayState.MISSED,  // -3
                DayState.MISSED,  // -2
                DayState.DONE,    // -1
                DayState.PENDING  // today
        ), days);
    }

    @Test
    public void monthCells_padsToMondayAndNumbersEveryDay() {
        // March 2026 starts on a Sunday, so six padding cells come first (Monday-first grid).
        List<HabitStatsCalculator.CalendarCell> cells = HabitStatsCalculator.monthCells(
                daily(1, "h", -30), done(0), YearMonth.of(2026, 3), TODAY_EPOCH);
        assertEquals(6 + 31, cells.size());
        for (int i = 0; i < 6; i++) assertNull(cells.get(i).date);
        assertEquals(1, cells.get(6).date.getDayOfMonth());
        assertEquals(DayState.DONE, cells.get(6 + 15).state);          // the 16th, done today
        assertEquals(DayState.FUTURE, cells.get(6 + 16).state);        // the 17th
        assertEquals(DayState.MISSED, cells.get(6 + 14).state);        // the 15th
        assertEquals(TODAY, cells.get(6 + 15).date);
    }

    @Test
    public void monthCells_aMonthStartingOnMonday_hasNoPadding() {
        List<HabitStatsCalculator.CalendarCell> cells = HabitStatsCalculator.monthCells(
                daily(1, "h", -400), done(), YearMonth.of(2026, 6), TODAY_EPOCH); // 1 June 2026 is a Monday
        assertEquals(30, cells.size());
        assertEquals(1, cells.get(0).date.getDayOfMonth());
    }

    @Test
    public void countsFor_andCountsByHabit_groupTheTable() {
        List<HabitCompletionEntity> all = Arrays.asList(
                completion(1, -1, 1), completion(1, 0, 1), completion(2, 0, 3));
        assertEquals(2, HabitStatsCalculator.countsFor(all, 1).size());
        assertEquals(Integer.valueOf(3), HabitStatsCalculator.countsFor(all, 2).get((int) TODAY_EPOCH));
        assertEquals(2, HabitStatsCalculator.countsByHabit(all).size());
    }
}
