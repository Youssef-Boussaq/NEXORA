package com.nexora.app.feature.finance.domain;

import androidx.annotation.NonNull;

import java.time.LocalDate;
import java.time.YearMonth;

/** A month stored as one integer, {@code year * 100 + month} (March 2026 = 202603), so it sorts and indexes well. */
public final class MonthKey {

    private MonthKey() {
    }

    public static int of(@NonNull YearMonth month) {
        return month.getYear() * 100 + month.getMonthValue();
    }

    public static int ofEpochDay(long epochDay) {
        return of(YearMonth.from(LocalDate.ofEpochDay(epochDay)));
    }

    @NonNull
    public static YearMonth toYearMonth(int key) {
        return YearMonth.of(key / 100, key % 100);
    }

    /** First day of the month as an epoch day. */
    public static int startDay(int key) {
        return (int) toYearMonth(key).atDay(1).toEpochDay();
    }

    /** Last day of the month as an epoch day. */
    public static int endDay(int key) {
        return (int) toYearMonth(key).atEndOfMonth().toEpochDay();
    }
}
