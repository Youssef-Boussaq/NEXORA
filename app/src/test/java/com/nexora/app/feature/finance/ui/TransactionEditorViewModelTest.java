package com.nexora.app.feature.finance.ui;

import static com.nexora.app.feature.finance.TestFinance.EXPENSE_OTHER;
import static com.nexora.app.feature.finance.TestFinance.FOOD;
import static com.nexora.app.feature.finance.TestFinance.INCOME_OTHER;
import static com.nexora.app.feature.finance.TestFinance.SALARY;
import static com.nexora.app.feature.finance.TestFinance.TODAY_EPOCH;
import static com.nexora.app.feature.finance.TestFinance.expense;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Observer;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.core.time.FakeClock;
import com.nexora.app.feature.finance.FakeFinanceRepository;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;
import com.nexora.app.feature.finance.domain.AmountError;
import com.nexora.app.feature.finance.domain.TransactionType;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class TransactionEditorViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    private FakeFinanceRepository repository;
    private TransactionEditorViewModel viewModel;
    private boolean closed;
    private Integer message;

    @Before
    public void setUp() {
        repository = new FakeFinanceRepository();
        viewModel = new TransactionEditorViewModel(repository,
                new com.nexora.app.feature.finance.FakeFinancePlusRepository(), FakeClock.mondayMorning());
        viewModel.getCloseEvents().observeForever((Observer<Event<Boolean>>) e -> closed |= e.getContentIfNotHandled() != null);
        viewModel.getMessages().observeForever((Observer<Event<Integer>>) e -> message = e.getContentIfNotHandled());
        viewModel.getForm().observeForever(f -> { });
        viewModel.getErrors().observeForever(e -> { });
        viewModel.getCategories().observeForever(viewModel::onCategoriesLoaded);
    }

    private TransactionForm form() {
        return viewModel.getForm().getValue();
    }

    @Test
    public void newTransaction_defaultsToAnExpenseToday_withTheFirstExpenseCategory() {
        viewModel.start(0L, TransactionType.EXPENSE);
        assertEquals(TransactionType.EXPENSE, form().type);
        assertEquals(TODAY_EPOCH, form().date);
        assertEquals(FOOD, form().categoryId);
        assertFalse(viewModel.isEditing().getValue());
    }

    @Test
    public void presetType_incomePicksAnIncomeCategory() {
        viewModel.start(0L, TransactionType.INCOME);
        assertEquals(TransactionType.INCOME, form().type);
        assertEquals(SALARY, form().categoryId);
    }

    @Test
    public void switchingType_switchesToACategoryOfThatType() {
        viewModel.start(0L, TransactionType.EXPENSE);
        viewModel.setCategory(EXPENSE_OTHER);
        viewModel.setType(TransactionType.INCOME);
        assertEquals(SALARY, form().categoryId);
        viewModel.setType(TransactionType.EXPENSE);
        assertEquals(FOOD, form().categoryId);
    }

    @Test
    public void save_createsTheTransaction_andCloses() {
        viewModel.start(0L, TransactionType.EXPENSE);
        viewModel.setAmountText("85,50");
        viewModel.setNote("  Lunch  ");
        viewModel.save();
        assertEquals(1, repository.savedTransactions.size());
        FinanceTransactionEntity saved = repository.savedTransactions.get(0);
        assertEquals(8_550, saved.amountMinor);
        assertEquals(TransactionType.EXPENSE, saved.type);
        assertEquals(FOOD, saved.categoryId);
        assertEquals("Lunch", saved.note);
        assertEquals("MAD", saved.currency);
        assertTrue(closed);
    }

    @Test
    public void save_withABadAmount_showsTheErrorAndSavesNothing() {
        viewModel.start(0L, TransactionType.EXPENSE);
        viewModel.setAmountText("0");
        viewModel.save();
        assertEquals(AmountError.ZERO, viewModel.getErrors().getValue().amount);
        assertTrue(repository.savedTransactions.isEmpty());
        assertFalse(closed);
    }

    @Test
    public void errorsClearAsSoonAsTheUserEdits() {
        viewModel.start(0L, TransactionType.EXPENSE);
        viewModel.save();
        assertNotNull(viewModel.getErrors().getValue().amount);
        viewModel.setAmountText("5");
        assertNull(viewModel.getErrors().getValue().amount);
    }

    @Test
    public void aFutureDate_isRejected() {
        viewModel.start(0L, TransactionType.EXPENSE);
        viewModel.setAmountText("5");
        viewModel.setDate((int) TODAY_EPOCH + 3);
        viewModel.save();
        assertNotNull(viewModel.getErrors().getValue().date);
        assertTrue(repository.savedTransactions.isEmpty());
    }

    @Test
    public void editing_loadsTheTransaction_andSavesChangesToTheSameRecord() {
        repository.setTransactions(expense(7, 12_345, FOOD, -2));
        viewModel.start(7L, TransactionType.EXPENSE);
        assertTrue(viewModel.isEditing().getValue());
        assertEquals("123.45", form().amountText);
        assertEquals(TODAY_EPOCH - 2, form().date);
        viewModel.setAmountText("200");
        viewModel.save();
        FinanceTransactionEntity saved = repository.savedTransactions.get(0);
        assertEquals(7, saved.id);
        assertEquals("uuid-7", saved.uuid);
        assertEquals(20_000, saved.amountMinor);
    }

    @Test
    public void editingAMissingTransaction_closesWithAMessage() {
        viewModel.start(99L, TransactionType.EXPENSE);
        assertTrue(closed);
        assertEquals(Integer.valueOf(R.string.error_transaction_not_found), message);
    }

    @Test
    public void startingTwice_keepsWhatTheUserTyped() {
        viewModel.start(0L, TransactionType.EXPENSE);
        viewModel.setAmountText("42");
        viewModel.start(0L, TransactionType.INCOME); // e.g. after rotation
        assertEquals("42", form().amountText);
        assertEquals(TransactionType.EXPENSE, form().type);
    }

    @Test
    public void delete_removesTheTransaction_andCloses() {
        repository.setTransactions(expense(7, 1_000, FOOD, 0));
        viewModel.start(7L, TransactionType.EXPENSE);
        viewModel.delete();
        assertEquals(7L, (long) repository.deletedTransactions.get(0));
        assertTrue(closed);
    }

    @Test
    public void delete_onANewTransaction_doesNothing() {
        viewModel.start(0L, TransactionType.EXPENSE);
        viewModel.delete();
        assertTrue(repository.deletedTransactions.isEmpty());
    }

    @Test
    public void aFailedSave_reportsAnError_andStaysOpen() {
        viewModel.start(0L, TransactionType.EXPENSE);
        viewModel.setAmountText("5");
        repository.failNextWrite = true;
        viewModel.save();
        assertEquals(Integer.valueOf(R.string.error_generic), message);
        assertFalse(closed);
        viewModel.save(); // the user can try again
        assertEquals(1, repository.savedTransactions.size());
    }

    @Test
    public void categoriesOfType_listsOnlyThatType() {
        viewModel.start(0L, TransactionType.EXPENSE);
        assertEquals(8, viewModel.categoriesOfType(TransactionType.EXPENSE).size());
        assertEquals(5, viewModel.categoriesOfType(TransactionType.INCOME).size());
        assertEquals(INCOME_OTHER, viewModel.categoriesOfType(TransactionType.INCOME).get(4).id);
    }
}
