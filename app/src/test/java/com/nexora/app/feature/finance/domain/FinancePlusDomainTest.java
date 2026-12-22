package com.nexora.app.feature.finance.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.nexora.app.feature.finance.data.AccountEntity;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;
import com.nexora.app.feature.finance.data.RecurringEntity;
import com.nexora.app.feature.finance.data.SavingsGoalEntity;
import com.nexora.app.feature.finance.data.TransferEntity;
import com.nexora.app.feature.tasks.domain.RecurrenceType;

import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Balances per account, goal progress, repeating-transaction planning and the search filter. */
public class FinancePlusDomainTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 3, 16);

    private static AccountEntity account(long id, long opening) {
        AccountEntity a = new AccountEntity();
        a.id = id;
        a.name = "Account " + id;
        a.openingBalanceMinor = opening;
        a.isDefault = id == 1;
        return a;
    }

    private static FinanceTransactionEntity tx(long id, TransactionType type, long amount, long accountId, int day, String note) {
        FinanceTransactionEntity t = new FinanceTransactionEntity();
        t.id = id;
        t.type = type;
        t.amountMinor = amount;
        t.accountId = accountId;
        t.categoryId = 6;
        t.date = day;
        t.note = note;
        return t;
    }

    private static TransferEntity transfer(long from, long to, long amount) {
        TransferEntity t = new TransferEntity();
        t.fromAccountId = from;
        t.toAccountId = to;
        t.amountMinor = amount;
        return t;
    }

    // ---- balances

    @Test
    public void accountBalance_isOpeningPlusIncomeMinusExpensesAndTransfers() {
        List<AccountEntity> accounts = Arrays.asList(account(1, 10_000), account(2, 5_000));
        List<FinanceTransactionEntity> txs = Arrays.asList(
                tx(1, TransactionType.INCOME, 20_000, 1, 1, ""),
                tx(2, TransactionType.EXPENSE, 3_000, 1, 1, ""),
                tx(3, TransactionType.EXPENSE, 1_000, 2, 1, ""));
        List<AccountBalance> result = AccountBalance.of(accounts, txs, Arrays.asList(transfer(1, 2, 4_000)));
        assertEquals(10_000 + 20_000 - 3_000 - 4_000, result.get(0).balanceMinor);
        assertEquals(5_000 - 1_000 + 4_000, result.get(1).balanceMinor);
    }

    @Test
    public void aTransfer_neverChangesTheTotal() {
        List<AccountEntity> accounts = Arrays.asList(account(1, 10_000), account(2, 5_000));
        List<FinanceTransactionEntity> txs = Arrays.asList(tx(1, TransactionType.EXPENSE, 700, 2, 1, ""));
        long without = AccountBalance.total(AccountBalance.of(accounts, txs, new ArrayList<>()));
        long with = AccountBalance.total(AccountBalance.of(accounts, txs, Arrays.asList(transfer(2, 1, 1_234), transfer(1, 2, 99))));
        assertEquals(without, with);
        // And it equals what the old single-balance formula gives: openings + income - expenses.
        assertEquals(15_000 - 700, with);
    }

    // ---- goals

    private static SavingsGoalEntity goal(long target, long saved, Integer date) {
        SavingsGoalEntity g = new SavingsGoalEntity();
        g.targetMinor = target;
        g.savedMinor = saved;
        g.targetDate = date;
        return g;
    }

    @Test
    public void goalProgress_roundsDown_andOnlyHits100WhenReached() {
        assertEquals(0, GoalProgress.of(goal(1_000, 0, null), TODAY).percent);
        assertEquals(99, GoalProgress.of(goal(1_000, 999, null), TODAY).percent);
        GoalProgress done = GoalProgress.of(goal(1_000, 1_000, null), TODAY);
        assertEquals(100, done.percent);
        assertTrue(done.reached);
        assertEquals(0, done.remainingMinor);
        assertEquals(100, GoalProgress.of(goal(1_000, 5_000, null), TODAY).percent);
    }

    @Test
    public void goalProgress_monthlyAmount_isRoundedUp_andNeedsAFutureDate() {
        int in90Days = (int) TODAY.plusDays(90).toEpochDay();
        GoalProgress p = GoalProgress.of(goal(100_000, 10_001, in90Days), TODAY);
        assertEquals(Integer.valueOf(90), p.daysLeft);
        assertEquals(Long.valueOf(30_000), p.monthlyNeededMinor); // 89 999 over 3 months = 29 999.67, rounded up
        assertNull(GoalProgress.of(goal(100_000, 0, null), TODAY).monthlyNeededMinor);
        assertNull(GoalProgress.of(goal(100_000, 0, (int) TODAY.minusDays(1).toEpochDay()), TODAY).monthlyNeededMinor);
        assertNull(GoalProgress.of(goal(100_000, 100_000, in90Days), TODAY).monthlyNeededMinor);
        assertEquals(Long.valueOf(500), GoalProgress.of(goal(500, 0, (int) TODAY.plusDays(2).toEpochDay()), TODAY).monthlyNeededMinor);
    }

    // ---- repeating transactions

    private static RecurringEntity recurring(RecurrenceType type, LocalDate next) {
        RecurringEntity r = new RecurringEntity();
        r.recurrenceType = type;
        r.nextDate = (int) next.toEpochDay();
        r.anchorDay = next.getDayOfMonth();
        return r;
    }

    @Test
    public void planner_postsNothingBeforeTheDate_andOneOnTheDate() {
        RecurringEntity r = recurring(RecurrenceType.MONTHLY, TODAY.plusDays(1));
        assertTrue(RecurringPlanner.plan(r, TODAY).datesToPost.isEmpty());
        assertEquals((int) TODAY.plusDays(1).toEpochDay(), RecurringPlanner.plan(r, TODAY).nextDate);

        RecurringEntity due = recurring(RecurrenceType.MONTHLY, TODAY);
        RecurringPlanner.Plan plan = RecurringPlanner.plan(due, TODAY);
        assertEquals(1, plan.datesToPost.size());
        assertEquals(TODAY, plan.datesToPost.get(0));
        assertEquals((int) LocalDate.of(2026, 4, 16).toEpochDay(), plan.nextDate);
    }

    @Test
    public void planner_catchesUpEveryMissedOccurrence_oldestFirst() {
        RecurringEntity r = recurring(RecurrenceType.MONTHLY, LocalDate.of(2026, 1, 31));
        RecurringPlanner.Plan plan = RecurringPlanner.plan(r, TODAY);
        assertEquals(Arrays.asList(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28)), plan.datesToPost);
        assertEquals((int) LocalDate.of(2026, 3, 31).toEpochDay(), plan.nextDate); // the 31st stays the 31st
    }

    @Test
    public void planner_neverPostsMoreThanTheCatchUpLimit() {
        RecurringEntity r = recurring(RecurrenceType.DAILY, TODAY.minusDays(1_000));
        assertEquals(RecurringPlanner.MAX_CATCH_UP, RecurringPlanner.plan(r, TODAY).datesToPost.size());
    }

    @Test
    public void resumingSkipsWhatWasMissedWhilePaused() {
        RecurringEntity r = recurring(RecurrenceType.WEEKLY, TODAY.minusDays(20));
        int first = RecurringPlanner.firstDateFrom(r, TODAY);
        assertFalse(LocalDate.ofEpochDay(first).isBefore(TODAY));
        assertTrue(LocalDate.ofEpochDay(first).isBefore(TODAY.plusDays(7)));
        assertEquals(TODAY.minusDays(20).getDayOfWeek(), LocalDate.ofEpochDay(first).getDayOfWeek());
    }

    @Test
    public void reminder_isDueInsideTheWindow_once() {
        RecurringEntity r = recurring(RecurrenceType.MONTHLY, TODAY.plusDays(3));
        r.remindDaysBefore = 3;
        assertTrue(RecurringPlanner.reminderDue(r, TODAY));
        assertFalse(RecurringPlanner.reminderDue(r, TODAY.minusDays(1))); // 4 days away
        r.lastRemindedFor = r.nextDate;
        assertFalse(RecurringPlanner.reminderDue(r, TODAY)); // already sent
        r.lastRemindedFor = 0;
        r.remindDaysBefore = 0;
        assertFalse(RecurringPlanner.reminderDue(r, TODAY)); // switched off
        r.remindDaysBefore = 3;
        r.isActive = false;
        assertFalse(RecurringPlanner.reminderDue(r, TODAY)); // paused
    }

    // ---- search filter

    @Test
    public void filter_withNothingSet_isNotActive() {
        assertFalse(TransactionFilter.none().isActive());
    }

    @Test
    public void filter_matchesWordsAmountsDatesAndAccount() {
        FinanceTransactionEntity t = tx(1, TransactionType.EXPENSE, 12_550, 2, 100, "Café with Zoé");
        assertTrue(new TransactionFilter("cafe zoe", null, null, null, null, 0).matches(t, "Food", "Bank"));
        assertTrue(new TransactionFilter("food", null, null, null, null, 0).matches(t, "Food", "Bank"));
        assertTrue(new TransactionFilter("bank", null, null, null, null, 0).matches(t, "Food", "Bank"));
        assertFalse(new TransactionFilter("pizza", null, null, null, null, 0).matches(t, "Food", "Bank"));
        assertTrue(new TransactionFilter("", 12_550L, 12_550L, null, null, 0).matches(t, "Food", "Bank")); // inclusive
        assertFalse(new TransactionFilter("", 12_551L, null, null, null, 0).matches(t, "Food", "Bank"));
        assertFalse(new TransactionFilter("", null, 12_549L, null, null, 0).matches(t, "Food", "Bank"));
        assertTrue(new TransactionFilter("", null, null, 100, 100, 0).matches(t, "Food", "Bank"));
        assertFalse(new TransactionFilter("", null, null, 101, null, 0).matches(t, "Food", "Bank"));
        assertFalse(new TransactionFilter("", null, null, null, 99, 0).matches(t, "Food", "Bank"));
        assertTrue(new TransactionFilter("", null, null, null, null, 2).matches(t, "Food", "Bank"));
        assertFalse(new TransactionFilter("", null, null, null, null, 1).matches(t, "Food", "Bank"));
    }
}
