package com.nexora.app.feature.finance.domain;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDate;
import java.time.YearMonth;

public class BudgetEvaluatorAndMonthKeyTest {

    // ---- budget levels (limit 1000.00 = 100000 centimes)

    @Test
    public void level_isOkBelowEightyPercent() {
        assertEquals(BudgetEvaluator.LEVEL_OK, BudgetEvaluator.level(0, 100_000));
        assertEquals(BudgetEvaluator.LEVEL_OK, BudgetEvaluator.level(79_999, 100_000));
    }

    @Test
    public void level_isWarningFromExactlyEightyPercent() {
        assertEquals(BudgetEvaluator.LEVEL_WARNING, BudgetEvaluator.level(80_000, 100_000));
        assertEquals(BudgetEvaluator.LEVEL_WARNING, BudgetEvaluator.level(99_999, 100_000));
    }

    @Test
    public void level_isExceededFromExactlyTheLimit() {
        assertEquals(BudgetEvaluator.LEVEL_EXCEEDED, BudgetEvaluator.level(100_000, 100_000));
        assertEquals(BudgetEvaluator.LEVEL_EXCEEDED, BudgetEvaluator.level(250_000, 100_000));
    }

    @Test
    public void level_detectsTheBoundaryExactlyEvenForOddLimits() {
        // 80 % of 1234 centimes is 987.2, so 987 is still ok and 988 is a warning.
        assertEquals(BudgetEvaluator.LEVEL_OK, BudgetEvaluator.level(987, 1_234));
        assertEquals(BudgetEvaluator.LEVEL_WARNING, BudgetEvaluator.level(988, 1_234));
    }

    @Test
    public void level_withNoUsableLimit_isAlwaysOk() {
        assertEquals(BudgetEvaluator.LEVEL_OK, BudgetEvaluator.level(5_000, 0));
        assertEquals(BudgetEvaluator.LEVEL_OK, BudgetEvaluator.level(5_000, -10));
    }

    @Test
    public void remaining_goesNegativeWhenExceeded() {
        assertEquals(25_000, BudgetEvaluator.remaining(75_000, 100_000));
        assertEquals(-20_000, BudgetEvaluator.remaining(120_000, 100_000));
    }

    @Test
    public void percentUsed_roundsAndIsNotCapped() {
        assertEquals(0, BudgetEvaluator.percentUsed(0, 100_000));
        assertEquals(33, BudgetEvaluator.percentUsed(33_333, 100_000));
        assertEquals(80, BudgetEvaluator.percentUsed(80_000, 100_000));
        assertEquals(125, BudgetEvaluator.percentUsed(125_000, 100_000));
        assertEquals(0, BudgetEvaluator.percentUsed(5_000, 0));
    }

    @Test
    public void progress_isCappedForTheBar() {
        assertEquals(100, BudgetEvaluator.progress(500_000, 100_000));
        assertEquals(50, BudgetEvaluator.progress(50_000, 100_000));
        assertEquals(0, BudgetEvaluator.progress(-5, 100_000));
    }

    @Test
    public void level_survivesVeryLargeAmountsWithoutOverflow() {
        // 99,999,999,999 centimes is the largest accepted single amount.
        assertEquals(BudgetEvaluator.LEVEL_EXCEEDED, BudgetEvaluator.level(99_999_999_999L, 99_999_999_999L));
        assertEquals(BudgetEvaluator.LEVEL_WARNING, BudgetEvaluator.level(80_000_000_000L, 99_999_999_999L));
    }

    // ---- month keys

    @Test
    public void monthKey_roundTrips() {
        assertEquals(202603, MonthKey.of(YearMonth.of(2026, 3)));
        assertEquals(YearMonth.of(2026, 3), MonthKey.toYearMonth(202603));
        assertEquals(YearMonth.of(2027, 1), MonthKey.toYearMonth(202701));
        assertEquals(202512, MonthKey.of(YearMonth.of(2025, 12)));
    }

    @Test
    public void monthKey_ofAnEpochDay_usesTheCalendarMonth() {
        assertEquals(202603, MonthKey.ofEpochDay(LocalDate.of(2026, 3, 31).toEpochDay()));
        assertEquals(202604, MonthKey.ofEpochDay(LocalDate.of(2026, 4, 1).toEpochDay()));
        assertEquals(202601, MonthKey.ofEpochDay(LocalDate.of(2026, 1, 1).toEpochDay()));
    }

    @Test
    public void monthKey_startAndEndDaysCoverTheWholeMonth() {
        assertEquals(LocalDate.of(2026, 2, 1).toEpochDay(), MonthKey.startDay(202602));
        assertEquals(LocalDate.of(2026, 2, 28).toEpochDay(), MonthKey.endDay(202602));
        assertEquals(LocalDate.of(2028, 2, 29).toEpochDay(), MonthKey.endDay(202802)); // leap year
        assertEquals(LocalDate.of(2026, 12, 31).toEpochDay(), MonthKey.endDay(202612));
    }
}
