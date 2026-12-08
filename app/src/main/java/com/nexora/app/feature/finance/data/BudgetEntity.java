package com.nexora.app.feature.finance.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * A spending limit for one month: either the overall month ({@code categoryId == 0}) or one expense category.
 * "Overall" is stored as 0 rather than NULL because SQLite's unique index would allow several NULLs.
 */
@Entity(
        tableName = "budget",
        indices = @Index(value = {"month", "categoryId"}, unique = true))
public class BudgetEntity {

    /** {@link #categoryId} value meaning "all expenses of the month". */
    public static final long OVERALL = 0L;

    @PrimaryKey(autoGenerate = true)
    public long id;

    /** The month as {@code year * 100 + month}, see {@link com.nexora.app.feature.finance.domain.MonthKey}. */
    public int month;

    /** An expense category id, or {@link #OVERALL}. */
    public long categoryId;

    /** The limit in minor units (centimes), greater than zero. */
    public long limitMinor;

    /**
     * The highest alert already shown for this budget (0 none, 1 warning at 80 %, 2 exceeded at 100 %), so the
     * same alert never repeats. It drops back when spending falls, so a later overspend alerts again.
     */
    public int lastAlertLevel;

    @NonNull
    public BudgetEntity copy() {
        BudgetEntity c = new BudgetEntity();
        c.id = id;
        c.month = month;
        c.categoryId = categoryId;
        c.limitMinor = limitMinor;
        c.lastAlertLevel = lastAlertLevel;
        return c;
    }
}
