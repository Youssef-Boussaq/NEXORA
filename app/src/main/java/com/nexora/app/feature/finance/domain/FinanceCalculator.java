package com.nexora.app.feature.finance.domain;

import androidx.annotation.NonNull;

import com.nexora.app.feature.finance.data.BudgetEntity;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Every figure the Finance screens and the Dashboard show, computed from the transaction list.
 * Nothing here is stored: balances and totals are recalculated, so editing or deleting a transaction
 * can never leave a summary out of date. All sums are exact integer arithmetic on minor units
 * ({@link Math#addExact} throws instead of silently overflowing).
 */
public final class FinanceCalculator {

    /** Income and expenses over a period. */
    public static final class PeriodSummary {
        public final long incomeMinor;
        public final long expensesMinor;
        public final int transactionCount;

        public PeriodSummary(long incomeMinor, long expensesMinor, int transactionCount) {
            this.incomeMinor = incomeMinor;
            this.expensesMinor = expensesMinor;
            this.transactionCount = transactionCount;
        }

        /** Income minus expenses (the savings of the period); negative when spending exceeds income. */
        public long netMinor() {
            return incomeMinor - expensesMinor;
        }
    }

    /** One month of the trend report. */
    public static final class MonthStat {
        @NonNull public final YearMonth month;
        @NonNull public final PeriodSummary summary;

        public MonthStat(@NonNull YearMonth month, @NonNull PeriodSummary summary) {
            this.month = month;
            this.summary = summary;
        }
    }

    /** Total spent in one expense category. */
    public static final class CategoryTotal {
        public final long categoryId;
        public final long totalMinor;

        public CategoryTotal(long categoryId, long totalMinor) {
            this.categoryId = categoryId;
            this.totalMinor = totalMinor;
        }
    }

    /** A budget with how much of it is used. */
    public static final class BudgetRow {
        @NonNull public final BudgetEntity budget;
        public final long spentMinor;

        public BudgetRow(@NonNull BudgetEntity budget, long spentMinor) {
            this.budget = budget;
            this.spentMinor = spentMinor;
        }

        public int level() {
            return BudgetEvaluator.level(spentMinor, budget.limitMinor);
        }

        public long remainingMinor() {
            return BudgetEvaluator.remaining(spentMinor, budget.limitMinor);
        }

        public int percentUsed() {
            return BudgetEvaluator.percentUsed(spentMinor, budget.limitMinor);
        }

        public int progress() {
            return BudgetEvaluator.progress(spentMinor, budget.limitMinor);
        }
    }

    private FinanceCalculator() {
    }

    /** Current balance: opening balance plus all income minus all expenses. */
    public static long balanceMinor(@NonNull List<FinanceTransactionEntity> all, long openingBalanceMinor) {
        long balance = openingBalanceMinor;
        for (FinanceTransactionEntity t : all) {
            balance = t.type == TransactionType.INCOME
                    ? Math.addExact(balance, t.amountMinor)
                    : Math.subtractExact(balance, t.amountMinor);
        }
        return balance;
    }

    /** Totals for transactions dated within {@code [startDay, endDay]}, both inclusive. */
    @NonNull
    public static PeriodSummary summarize(@NonNull List<FinanceTransactionEntity> all, long startDay, long endDay) {
        long income = 0;
        long expenses = 0;
        int count = 0;
        for (FinanceTransactionEntity t : all) {
            if (t.date < startDay || t.date > endDay) continue;
            count++;
            if (t.type == TransactionType.INCOME) {
                income = Math.addExact(income, t.amountMinor);
            } else {
                expenses = Math.addExact(expenses, t.amountMinor);
            }
        }
        return new PeriodSummary(income, expenses, count);
    }

    @NonNull
    public static PeriodSummary month(@NonNull List<FinanceTransactionEntity> all, @NonNull YearMonth month) {
        return summarize(all, month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay());
    }

    @NonNull
    public static PeriodSummary day(@NonNull List<FinanceTransactionEntity> all, @NonNull LocalDate day) {
        return summarize(all, day.toEpochDay(), day.toEpochDay());
    }

    /** The calendar week (Monday to Sunday) that contains {@code day}. */
    @NonNull
    public static PeriodSummary week(@NonNull List<FinanceTransactionEntity> all, @NonNull LocalDate day) {
        LocalDate monday = day.with(DayOfWeek.MONDAY);
        return summarize(all, monday.toEpochDay(), monday.plusDays(6).toEpochDay());
    }

    /** The {@code months} months ending with {@code last}, oldest first. */
    @NonNull
    public static List<MonthStat> trend(@NonNull List<FinanceTransactionEntity> all, @NonNull YearMonth last, int months) {
        List<MonthStat> stats = new ArrayList<>();
        for (int i = months - 1; i >= 0; i--) {
            YearMonth m = last.minusMonths(i);
            stats.add(new MonthStat(m, month(all, m)));
        }
        return stats;
    }

    /** Expenses of a month per category, largest first. */
    @NonNull
    public static List<CategoryTotal> expensesByCategory(@NonNull List<FinanceTransactionEntity> all,
                                                         @NonNull YearMonth month) {
        long start = month.atDay(1).toEpochDay();
        long end = month.atEndOfMonth().toEpochDay();
        Map<Long, Long> totals = new HashMap<>();
        for (FinanceTransactionEntity t : all) {
            if (t.type != TransactionType.EXPENSE || t.date < start || t.date > end) continue;
            totals.merge(t.categoryId, t.amountMinor, Math::addExact);
        }
        List<CategoryTotal> result = new ArrayList<>();
        for (Map.Entry<Long, Long> e : totals.entrySet()) {
            result.add(new CategoryTotal(e.getKey(), e.getValue()));
        }
        result.sort((a, b) -> {
            int c = Long.compare(b.totalMinor, a.totalMinor);
            return c != 0 ? c : Long.compare(a.categoryId, b.categoryId);
        });
        return result;
    }

    /** The month's transactions newest day first, each day preceded by a header with the day's net. */
    @NonNull
    public static List<TransactionListItem> monthList(@NonNull List<FinanceTransactionEntity> all,
                                                      @NonNull YearMonth month) {
        long start = month.atDay(1).toEpochDay();
        long end = month.atEndOfMonth().toEpochDay();
        List<FinanceTransactionEntity> inMonth = new ArrayList<>();
        for (FinanceTransactionEntity t : all) {
            if (t.date >= start && t.date <= end) inMonth.add(t);
        }
        return dayList(inMonth);
    }

    /** Any selection of transactions, newest day first, each day preceded by a header with the day's net. */
    @NonNull
    public static List<TransactionListItem> dayList(@NonNull List<FinanceTransactionEntity> selected) {
        List<FinanceTransactionEntity> inMonth = new ArrayList<>(selected);
        inMonth.sort((a, b) -> {
            int c = Integer.compare(b.date, a.date);
            return c != 0 ? c : Long.compare(b.id, a.id);
        });

        List<TransactionListItem> items = new ArrayList<>();
        int index = 0;
        while (index < inMonth.size()) {
            int day = inMonth.get(index).date;
            int groupEnd = index;
            long net = 0;
            while (groupEnd < inMonth.size() && inMonth.get(groupEnd).date == day) {
                FinanceTransactionEntity t = inMonth.get(groupEnd);
                net = t.type == TransactionType.INCOME ? Math.addExact(net, t.amountMinor)
                        : Math.subtractExact(net, t.amountMinor);
                groupEnd++;
            }
            items.add(TransactionListItem.dayHeader(day, net));
            for (int i = index; i < groupEnd; i++) {
                items.add(TransactionListItem.transaction(inMonth.get(i)));
            }
            index = groupEnd;
        }
        return items;
    }

    /**
     * The budgets of a month with their spending: the overall budget first, then the category budgets in
     * category order.
     */
    @NonNull
    public static List<BudgetRow> budgetRows(@NonNull List<BudgetEntity> budgets,
                                             @NonNull List<FinanceTransactionEntity> all,
                                             @NonNull YearMonth month) {
        int key = MonthKey.of(month);
        long start = month.atDay(1).toEpochDay();
        long end = month.atEndOfMonth().toEpochDay();
        long overallSpent = 0;
        Map<Long, Long> byCategory = new HashMap<>();
        for (FinanceTransactionEntity t : all) {
            if (t.type != TransactionType.EXPENSE || t.date < start || t.date > end) continue;
            overallSpent = Math.addExact(overallSpent, t.amountMinor);
            byCategory.merge(t.categoryId, t.amountMinor, Math::addExact);
        }
        List<BudgetRow> rows = new ArrayList<>();
        for (BudgetEntity b : budgets) {
            if (b.month != key) continue;
            long spent = b.categoryId == BudgetEntity.OVERALL ? overallSpent
                    : byCategory.getOrDefault(b.categoryId, 0L);
            rows.add(new BudgetRow(b, spent));
        }
        rows.sort((a, b) -> Long.compare(a.budget.categoryId, b.budget.categoryId)); // OVERALL (0) sorts first
        return rows;
    }
}
