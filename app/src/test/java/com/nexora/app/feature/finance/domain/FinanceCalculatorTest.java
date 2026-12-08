package com.nexora.app.feature.finance.domain;

import static com.nexora.app.feature.finance.TestFinance.BILLS;
import static com.nexora.app.feature.finance.TestFinance.ENTERTAINMENT;
import static com.nexora.app.feature.finance.TestFinance.FOOD;
import static com.nexora.app.feature.finance.TestFinance.MARCH;
import static com.nexora.app.feature.finance.TestFinance.MARCH_KEY;
import static com.nexora.app.feature.finance.TestFinance.SALARY;
import static com.nexora.app.feature.finance.TestFinance.TODAY;
import static com.nexora.app.feature.finance.TestFinance.TODAY_EPOCH;
import static com.nexora.app.feature.finance.TestFinance.TRANSPORT;
import static com.nexora.app.feature.finance.TestFinance.budget;
import static com.nexora.app.feature.finance.TestFinance.expense;
import static com.nexora.app.feature.finance.TestFinance.income;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.nexora.app.feature.finance.data.BudgetEntity;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;

import org.junit.Test;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class FinanceCalculatorTest {

    private static List<FinanceTransactionEntity> list(FinanceTransactionEntity... items) {
        return new ArrayList<>(Arrays.asList(items));
    }

    // ---- balance

    @Test
    public void balance_isOpeningPlusIncomeMinusExpenses() {
        List<FinanceTransactionEntity> all = list(
                income(1, 500_000, SALARY, -3), expense(2, 12_345, FOOD, -2), expense(3, 5_000, BILLS, -1));
        assertEquals(100_000 + 500_000 - 12_345 - 5_000, FinanceCalculator.balanceMinor(all, 100_000));
    }

    @Test
    public void balance_withNothing_isTheOpeningBalance_andCanGoNegative() {
        assertEquals(0, FinanceCalculator.balanceMinor(list(), 0));
        assertEquals(7_000, FinanceCalculator.balanceMinor(list(), 7_000));
        assertEquals(-2_000, FinanceCalculator.balanceMinor(list(expense(1, 2_000, FOOD, 0)), 0));
    }

    @Test
    public void balance_isExactAcrossThousandsOfSmallAmounts() {
        List<FinanceTransactionEntity> all = new ArrayList<>();
        for (int i = 0; i < 5_000; i++) all.add(income(i + 1, 1, SALARY, 0));      // 5000 x 0.01
        for (int i = 0; i < 2_000; i++) all.add(expense(10_000 + i, 1, FOOD, 0));  // 2000 x 0.01
        assertEquals(3_000, FinanceCalculator.balanceMinor(all, 0)); // exactly 30.00, no drift
    }

    @Test(expected = ArithmeticException.class)
    public void balance_refusesToOverflowSilently() {
        FinanceCalculator.balanceMinor(list(income(1, 1, SALARY, 0)), Long.MAX_VALUE);
    }

    @Test
    public void editingOrDeletingATransaction_changesTheBalanceAccordingly() {
        List<FinanceTransactionEntity> all = list(income(1, 100_000, SALARY, 0), expense(2, 30_000, FOOD, 0));
        assertEquals(70_000, FinanceCalculator.balanceMinor(all, 0));
        all.get(1).amountMinor = 10_000;                       // edited
        assertEquals(90_000, FinanceCalculator.balanceMinor(all, 0));
        all.remove(1);                                          // deleted
        assertEquals(100_000, FinanceCalculator.balanceMinor(all, 0));
    }

    // ---- periods

    @Test
    public void summarize_includesBothEndsOfTheRange() {
        List<FinanceTransactionEntity> all = list(
                expense(1, 100, FOOD, -1),   // before
                expense(2, 200, FOOD, 0),    // first day
                expense(3, 400, FOOD, 3),    // last day
                expense(4, 800, FOOD, 4));   // after
        FinanceCalculator.PeriodSummary s = FinanceCalculator.summarize(all, TODAY_EPOCH, TODAY_EPOCH + 3);
        assertEquals(600, s.expensesMinor);
        assertEquals(2, s.transactionCount);
    }

    @Test
    public void month_separatesIncomeExpensesAndSavings() {
        List<FinanceTransactionEntity> all = list(
                income(1, 800_000, SALARY, -10),          // 6 March
                expense(2, 150_000, BILLS, -5),
                expense(3, 50_000, FOOD, 0),
                expense(4, 99_999, FOOD, -20),            // 24 February: another month
                income(5, 99_999, SALARY, 20));           // 5 April: another month
        FinanceCalculator.PeriodSummary m = FinanceCalculator.month(all, MARCH);
        assertEquals(800_000, m.incomeMinor);
        assertEquals(200_000, m.expensesMinor);
        assertEquals(600_000, m.netMinor());
        assertEquals(3, m.transactionCount);
    }

    @Test
    public void savings_canBeNegative() {
        FinanceCalculator.PeriodSummary m = FinanceCalculator.month(
                list(income(1, 1_000, SALARY, 0), expense(2, 5_000, FOOD, 0)), MARCH);
        assertEquals(-4_000, m.netMinor());
    }

    @Test
    public void day_countsOnlyThatDay() {
        FinanceCalculator.PeriodSummary d = FinanceCalculator.day(
                list(expense(1, 100, FOOD, 0), expense(2, 200, FOOD, 0), expense(3, 400, FOOD, -1)), TODAY);
        assertEquals(300, d.expensesMinor);
        assertEquals(2, d.transactionCount);
    }

    @Test
    public void week_runsMondayToSunday() {
        // 16 March 2026 is a Monday: the week is 16 – 22 March.
        List<FinanceTransactionEntity> all = list(
                expense(1, 1, FOOD, -1),    // Sunday 15: previous week
                expense(2, 10, FOOD, 0),    // Monday 16
                expense(3, 100, FOOD, 6),   // Sunday 22
                expense(4, 1_000, FOOD, 7)); // Monday 23: next week
        assertEquals(110, FinanceCalculator.week(all, TODAY).expensesMinor);
        assertEquals(110, FinanceCalculator.week(all, TODAY.plusDays(3)).expensesMinor); // Thursday of the same week
    }

    // ---- reports

    @Test
    public void trend_listsSixMonthsOldestFirst_acrossTheYearBoundary() {
        List<FinanceTransactionEntity> all = list(
                income(1, 300, SALARY, -100),   // 6 December 2025
                expense(2, 40, FOOD, -60),      // 15 January 2026
                expense(3, 5, FOOD, 0));        // March
        List<FinanceCalculator.MonthStat> trend = FinanceCalculator.trend(all, MARCH, 6);
        assertEquals(6, trend.size());
        assertEquals(YearMonth.of(2025, 10), trend.get(0).month);
        assertEquals(YearMonth.of(2025, 12), trend.get(2).month);
        assertEquals(YearMonth.of(2026, 3), trend.get(5).month);
        assertEquals(300, trend.get(2).summary.incomeMinor);
        assertEquals(40, trend.get(3).summary.expensesMinor);
        assertEquals(0, trend.get(1).summary.transactionCount);
        assertEquals(5, trend.get(5).summary.expensesMinor);
    }

    @Test
    public void expensesByCategory_isSortedLargestFirst_ignoresIncomeAndOtherMonths() {
        List<FinanceTransactionEntity> all = list(
                expense(1, 100, FOOD, 0), expense(2, 300, FOOD, -1),
                expense(3, 500, TRANSPORT, -2),
                expense(4, 350, BILLS, -3),
                income(5, 9_999, SALARY, 0),
                expense(6, 7_777, ENTERTAINMENT, -40)); // February
        List<FinanceCalculator.CategoryTotal> totals = FinanceCalculator.expensesByCategory(all, MARCH);
        assertEquals(3, totals.size());
        assertEquals(TRANSPORT, totals.get(0).categoryId);
        assertEquals(500, totals.get(0).totalMinor);
        assertEquals(FOOD, totals.get(1).categoryId);
        assertEquals(400, totals.get(1).totalMinor);
        assertEquals(BILLS, totals.get(2).categoryId);
        assertEquals(350, totals.get(2).totalMinor);
    }

    @Test
    public void expensesByCategory_breaksTiesByCategoryId() {
        List<FinanceCalculator.CategoryTotal> totals = FinanceCalculator.expensesByCategory(
                list(expense(1, 100, BILLS, 0), expense(2, 100, FOOD, 0)), MARCH);
        assertEquals(FOOD, totals.get(0).categoryId); // FOOD (6) before BILLS (12)
        assertEquals(BILLS, totals.get(1).categoryId);
    }

    // ---- transaction list

    @Test
    public void monthList_groupsByDay_newestFirst_withTheDaysNet() {
        List<FinanceTransactionEntity> all = list(
                expense(1, 200, FOOD, -2),
                income(2, 1_000, SALARY, 0),
                expense(3, 300, FOOD, 0),
                expense(4, 50, TRANSPORT, 0),
                expense(5, 7, FOOD, -40));  // other month
        List<TransactionListItem> items = FinanceCalculator.monthList(all, MARCH);

        assertEquals(6, items.size()); // 2 headers + 4 transactions
        assertEquals(TransactionListItem.Type.DAY_HEADER, items.get(0).type);
        assertEquals((int) TODAY_EPOCH, items.get(0).day);
        assertEquals(1_000 - 300 - 50, items.get(0).dayNetMinor);
        // Within a day, the most recently added first (highest id).
        assertEquals(4, items.get(1).transaction.id);
        assertEquals(3, items.get(2).transaction.id);
        assertEquals(2, items.get(3).transaction.id);
        assertEquals(TransactionListItem.Type.DAY_HEADER, items.get(4).type);
        assertEquals(-200, items.get(4).dayNetMinor);
        assertEquals(1, items.get(5).transaction.id);
    }

    @Test
    public void monthList_ofAnEmptyMonth_isEmpty() {
        assertTrue(FinanceCalculator.monthList(list(expense(1, 5, FOOD, -90)), MARCH).isEmpty());
    }

    @Test
    public void listItems_haveStableKeysAndDetectChanges() {
        FinanceTransactionEntity t = expense(9, 100, FOOD, 0);
        TransactionListItem item = TransactionListItem.transaction(t);
        assertEquals("t:9", item.key());
        assertEquals("d:" + TODAY_EPOCH, TransactionListItem.dayHeader((int) TODAY_EPOCH, 5).key());
        FinanceTransactionEntity changed = t.copy();
        changed.amountMinor = 101;
        assertTrue(item.sameContent(TransactionListItem.transaction(t.copy())));
        assertEquals(false, item.sameContent(TransactionListItem.transaction(changed)));
    }

    // ---- budgets

    @Test
    public void budgetRows_putTheOverallBudgetFirst_andSumTheRightExpenses() {
        List<FinanceTransactionEntity> all = list(
                expense(1, 30_000, FOOD, 0), expense(2, 20_000, FOOD, -1), expense(3, 10_000, BILLS, -2),
                income(4, 999_999, SALARY, 0),
                expense(5, 88_888, FOOD, -40)); // February: not counted
        List<BudgetEntity> budgets = Arrays.asList(
                budget(1, MARCH_KEY, FOOD, 60_000),
                budget(2, MARCH_KEY, BudgetEntity.OVERALL, 100_000),
                budget(3, 202602, FOOD, 1_000)); // another month: not listed
        List<FinanceCalculator.BudgetRow> rows = FinanceCalculator.budgetRows(budgets, all, MARCH);

        assertEquals(2, rows.size());
        assertEquals(BudgetEntity.OVERALL, rows.get(0).budget.categoryId);
        assertEquals(60_000, rows.get(0).spentMinor);          // all March expenses
        assertEquals(FOOD, rows.get(1).budget.categoryId);
        assertEquals(50_000, rows.get(1).spentMinor);          // food only
    }

    @Test
    public void budgetRow_reportsLevelRemainingAndProgress() {
        List<FinanceCalculator.BudgetRow> rows = FinanceCalculator.budgetRows(
                Arrays.asList(budget(1, MARCH_KEY, FOOD, 50_000)),
                list(expense(1, 42_000, FOOD, 0)), MARCH);
        FinanceCalculator.BudgetRow row = rows.get(0);
        assertEquals(BudgetEvaluator.LEVEL_WARNING, row.level());
        assertEquals(8_000, row.remainingMinor());
        assertEquals(84, row.percentUsed());
        assertEquals(84, row.progress());
    }

    @Test
    public void budgetRow_whenOverspent_hasNegativeRemainingAndACappedBar() {
        FinanceCalculator.BudgetRow row = FinanceCalculator.budgetRows(
                Arrays.asList(budget(1, MARCH_KEY, FOOD, 10_000)),
                list(expense(1, 15_000, FOOD, 0)), MARCH).get(0);
        assertEquals(BudgetEvaluator.LEVEL_EXCEEDED, row.level());
        assertEquals(-5_000, row.remainingMinor());
        assertEquals(150, row.percentUsed());
        assertEquals(100, row.progress());
    }

    @Test
    public void budgetRows_withNoBudgetsOrNoSpending_areHandled() {
        assertTrue(FinanceCalculator.budgetRows(new ArrayList<>(), list(expense(1, 5, FOOD, 0)), MARCH).isEmpty());
        FinanceCalculator.BudgetRow row = FinanceCalculator.budgetRows(
                Arrays.asList(budget(1, MARCH_KEY, FOOD, 10_000)), list(), MARCH).get(0);
        assertEquals(0, row.spentMinor);
        assertEquals(BudgetEvaluator.LEVEL_OK, row.level());
    }
}
