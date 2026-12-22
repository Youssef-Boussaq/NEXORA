package com.nexora.app.feature.finance.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.nexora.app.R;
import com.nexora.app.feature.finance.FakeFinancePlusRepository;
import com.nexora.app.feature.finance.FakeFinanceRepository;
import com.nexora.app.feature.finance.domain.AccountType;
import com.nexora.app.feature.finance.domain.TransactionType;
import com.nexora.app.feature.tasks.domain.RecurrenceType;
import com.nexora.app.core.time.FakeClock;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class FinancePlusViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    private FakeFinancePlusRepository plus;
    private FinancePlusViewModel viewModel;

    @Before
    public void setUp() {
        plus = new FakeFinancePlusRepository();
        viewModel = new FinancePlusViewModel(new FakeFinanceRepository(), plus, FakeClock.mondayMorning());
    }

    @Test
    public void saveAccount_parsesTheOpeningBalance_andRejectsBadInput() {
        assertNull(viewModel.saveAccount(0, "Bank", AccountType.BANK, "1 234,50".replace(" ", "")));
        assertEquals(123_450L, plus.savedAccounts.get(0).openingBalanceMinor);
        assertNull(viewModel.saveAccount(0, "Cash", AccountType.CASH, "")); // empty = 0
        assertEquals(0L, plus.savedAccounts.get(1).openingBalanceMinor);
        assertEquals(Integer.valueOf(R.string.account_invalid), viewModel.saveAccount(0, "  ", AccountType.CASH, "0"));
        assertNotNull(viewModel.saveAccount(0, "X", AccountType.CASH, "abc"));
        assertEquals(2, plus.savedAccounts.size());
    }

    @Test
    public void saveTransfer_needsTwoDifferentAccounts_andAPositiveAmount() {
        assertEquals(Integer.valueOf(R.string.transfer_same), viewModel.saveTransfer(1, 1, "10", ""));
        assertNotNull(viewModel.saveTransfer(1, 2, "0", ""));
        assertNotNull(viewModel.saveTransfer(1, 2, "", ""));
        assertNull(viewModel.saveTransfer(1, 2, "10.25", " rent "));
        assertEquals(1_025L, plus.savedTransfers.get(0).amountMinor);
        assertEquals("rent", plus.savedTransfers.get(0).note);
        assertEquals(1, plus.savedTransfers.size());
    }

    @Test
    public void goals_validateNameAndTarget_andAdjustWithTheRightSign() {
        assertEquals(Integer.valueOf(R.string.goal_invalid), viewModel.saveGoal(0, "", "100", null));
        assertNotNull(viewModel.saveGoal(0, "Trip", "0", null));
        assertNull(viewModel.saveGoal(0, "Trip", "5000", 20_000));
        assertEquals(500_000L, plus.savedGoals.get(0).targetMinor);
        assertNull(viewModel.adjustGoal(1, "20", true));
        assertNull(viewModel.adjustGoal(1, "5.50", false));
        assertEquals(2_000L, (long) plus.adjusted.get(0));
        assertEquals(-550L, (long) plus.adjusted.get(1));
        assertNotNull(viewModel.adjustGoal(1, "-5", true));
    }

    @Test
    public void saveRecurring_needsAmountAndCategory() {
        assertNotNull(viewModel.saveRecurring(0, TransactionType.EXPENSE, "", 6, 1, "Rent",
                RecurrenceType.MONTHLY, 1, 20_000, 3, true));
        assertEquals(Integer.valueOf(R.string.error_category_required), viewModel.saveRecurring(0,
                TransactionType.EXPENSE, "3000", 0, 1, "Rent", RecurrenceType.MONTHLY, 1, 20_000, 3, true));
        assertNull(viewModel.saveRecurring(0, TransactionType.EXPENSE, "3000", 6, 1, "Rent",
                RecurrenceType.MONTHLY, 1, 20_000, 3, true));
        assertEquals(300_000L, plus.savedRecurring.get(0).amountMinor);
        assertEquals(3, plus.savedRecurring.get(0).remindDaysBefore);
    }

    @Test
    public void saveCategory_needsAName() {
        assertEquals(Integer.valueOf(R.string.category_invalid),
                viewModel.saveCategory(0, " ", TransactionType.EXPENSE, "wallet", "red"));
        assertNull(viewModel.saveCategory(0, "Pets", TransactionType.EXPENSE, "home", "teal"));
        assertEquals("home", plus.savedCategories.get(0).iconKey);
        assertEquals("teal", plus.savedCategories.get(0).colorKey);
    }
}
