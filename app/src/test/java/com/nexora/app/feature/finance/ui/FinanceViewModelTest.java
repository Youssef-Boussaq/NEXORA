package com.nexora.app.feature.finance.ui;

import static com.nexora.app.feature.finance.TestFinance.BILLS;
import static com.nexora.app.feature.finance.TestFinance.FOOD;
import static com.nexora.app.feature.finance.TestFinance.MARCH_KEY;
import static com.nexora.app.feature.finance.TestFinance.SALARY;
import static com.nexora.app.feature.finance.TestFinance.TODAY;
import static com.nexora.app.feature.finance.TestFinance.budget;
import static com.nexora.app.feature.finance.TestFinance.expense;
import static com.nexora.app.feature.finance.TestFinance.income;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.feature.finance.FakeFinanceRepository;
import com.nexora.app.feature.finance.domain.AmountError;
import com.nexora.app.feature.finance.domain.BudgetEvaluator;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.LocalDate;
import java.time.YearMonth;

public class FinanceViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    private FakeFinanceRepository repository;
    private MutableLiveData<LocalDate> today;
    private FinanceViewModel viewModel;
    private Integer message;

    @Before
    public void setUp() {
        repository = new FakeFinanceRepository();
        today = new MutableLiveData<>(TODAY);
        viewModel = new FinanceViewModel(repository, new com.nexora.app.feature.finance.FakeFinancePlusRepository(), today);
        viewModel.getState().observeForever(s -> { });
        viewModel.getMessages().observeForever((androidx.lifecycle.Observer<Event<Integer>>) e -> message = e.getContentIfNotHandled());
    }

    private FinanceViewModel.State state() {
        return viewModel.getState().getValue();
    }

    @Test
    public void startsOnTheCurrentMonth_withNoNextMonth() {
        assertEquals(YearMonth.of(2026, 3), state().month);
        assertFalse(state().canGoNext);
        assertFalse(state().hasAnyTransactions);
        assertEquals(0, state().balanceMinor);
    }

    @Test
    public void balance_combinesOpeningBalanceAndAllMonths() {
        repository.openingBalance.setValue(100_000L);
        repository.setTransactions(income(1, 500_000, SALARY, -3), expense(2, 20_000, FOOD, -2), expense(3, 7_000, FOOD, -45));
        assertEquals(100_000 + 500_000 - 20_000 - 7_000, state().balanceMinor);
        assertTrue(state().hasAnyTransactions);
    }

    @Test
    public void monthSummary_coversOnlyTheShownMonth() {
        repository.setTransactions(income(1, 500_000, SALARY, -3), expense(2, 20_000, FOOD, -2), expense(3, 7_000, FOOD, -45));
        assertEquals(500_000, state().monthSummary.incomeMinor);
        assertEquals(20_000, state().monthSummary.expensesMinor);
        assertEquals(4, state().transactions.size()); // two days: a header and a row each
    }

    @Test
    public void navigatingMonths_changesTheListButNotTheBalance() {
        repository.setTransactions(expense(1, 20_000, FOOD, -2), expense(2, 7_000, FOOD, -25));
        long balance = state().balanceMinor;
        viewModel.showPreviousMonth();
        assertEquals(YearMonth.of(2026, 2), state().month);
        assertEquals(7_000, state().monthSummary.expensesMinor);
        assertEquals(balance, state().balanceMinor);
        assertTrue(state().canGoNext);
        viewModel.showNextMonth();
        assertEquals(YearMonth.of(2026, 3), state().month);
    }

    @Test
    public void cannotNavigatePastTheCurrentMonth() {
        viewModel.showNextMonth();
        assertEquals(YearMonth.of(2026, 3), state().month);
    }

    @Test
    public void budgetRows_reflectSpendingAndLevel() {
        repository.setTransactions(expense(1, 85_000, FOOD, -1), expense(2, 5_000, BILLS, -1));
        repository.setBudgets(budget(1, MARCH_KEY, FOOD, 100_000));
        assertEquals(1, state().budgets.size());
        assertEquals(85_000, state().budgets.get(0).spentMinor);
        assertEquals(BudgetEvaluator.LEVEL_WARNING, state().budgets.get(0).level());
    }

    @Test
    public void midnightRollover_moves_todayAndWeekFigures() {
        repository.setTransactions(expense(1, 1_000, FOOD, 0));
        assertEquals(1_000, state().todaySummary.expensesMinor);
        today.setValue(TODAY.plusDays(1));
        assertEquals(0, state().todaySummary.expensesMinor);
        assertEquals(1_000, state().weekSummary.expensesMinor);
    }

    @Test
    public void openingBalance_isSavedAndAcknowledged() {
        assertNull(viewModel.setOpeningBalance("1 500,50"));
        assertEquals(150_050L, (long) repository.openingBalanceCalls.get(0));
        assertEquals(Integer.valueOf(R.string.finance_opening_balance_saved), message);
        assertEquals(150_050, state().balanceMinor);
    }

    @Test
    public void openingBalance_rejectsBadInput_withoutSaving() {
        assertEquals(AmountError.INVALID, viewModel.setOpeningBalance("abc"));
        assertEquals(AmountError.NEGATIVE, viewModel.setOpeningBalance("-5"));
        assertEquals(AmountError.EMPTY, viewModel.setOpeningBalance(""));
        assertTrue(repository.openingBalanceCalls.isEmpty());
    }

    @Test
    public void openingBalance_acceptsZero() {
        assertNull(viewModel.setOpeningBalance("0"));
        assertEquals(0L, (long) repository.openingBalanceCalls.get(0));
    }

    @Test
    public void deleteBudget_reportsSuccessOrFailure() {
        repository.setBudgets(budget(5, MARCH_KEY, FOOD, 1_000));
        viewModel.deleteBudget(5);
        assertEquals(Integer.valueOf(R.string.budget_deleted), message);
        assertEquals(5L, (long) repository.deletedBudgets.get(0));
        repository.failNextWrite = true;
        viewModel.deleteBudget(6);
        assertEquals(Integer.valueOf(R.string.error_generic), message);
    }

    @Test
    public void search_showsMatchesFromEveryMonth_andClearingGoesBack() {
        com.nexora.app.feature.finance.data.FinanceTransactionEntity old = com.nexora.app.feature.finance.TestFinance.expense(1, 4_000, com.nexora.app.feature.finance.TestFinance.FOOD, -70);
        old.note = "Pizza night";
        com.nexora.app.feature.finance.data.FinanceTransactionEntity recent = com.nexora.app.feature.finance.TestFinance.expense(2, 900, com.nexora.app.feature.finance.TestFinance.FOOD, -1);
        recent.note = "Bread";
        repository.setTransactions(old, recent);
        assertEquals(1, state().transactions.stream().filter(i -> i.type == com.nexora.app.feature.finance.domain.TransactionListItem.Type.TRANSACTION).count());

        viewModel.setFilter(new com.nexora.app.feature.finance.domain.TransactionFilter("pizza", null, null, null, null, 0));
        assertEquals(1, state().filterCount);
        assertEquals(true, state().filter.isActive());
        assertEquals(2, state().transactions.size()); // a day header and the match

        viewModel.setFilter(new com.nexora.app.feature.finance.domain.TransactionFilter("", 1_000L, null, null, null, 0));
        assertEquals(1, state().filterCount); // only the 40.00 one is at least 10.00

        viewModel.setFilter(com.nexora.app.feature.finance.domain.TransactionFilter.none());
        assertEquals(false, state().filter.isActive());
        assertEquals(0, state().filterCount);
    }
}
