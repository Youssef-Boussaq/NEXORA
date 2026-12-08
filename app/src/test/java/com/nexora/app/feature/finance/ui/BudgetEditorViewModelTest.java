package com.nexora.app.feature.finance.ui;

import static com.nexora.app.feature.finance.TestFinance.BILLS;
import static com.nexora.app.feature.finance.TestFinance.FOOD;
import static com.nexora.app.feature.finance.TestFinance.MARCH_KEY;
import static com.nexora.app.feature.finance.TestFinance.TRANSPORT;
import static com.nexora.app.feature.finance.TestFinance.budget;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Observer;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.feature.finance.FakeFinanceRepository;
import com.nexora.app.feature.finance.data.BudgetEntity;
import com.nexora.app.feature.finance.domain.AmountError;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.List;

public class BudgetEditorViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    private FakeFinanceRepository repository;
    private BudgetEditorViewModel viewModel;
    private boolean closed;
    private Integer message;

    @Before
    public void setUp() {
        repository = new FakeFinanceRepository();
        viewModel = new BudgetEditorViewModel(repository);
        viewModel.getCloseEvents().observeForever((Observer<Event<Boolean>>) e -> closed |= e.getContentIfNotHandled() != null);
        viewModel.getMessages().observeForever((Observer<Event<Integer>>) e -> message = e.getContentIfNotHandled());
        viewModel.getForm().observeForever(f -> { });
        viewModel.getOptions().observeForever(o -> { });
        viewModel.getLimitError().observeForever(e -> { });
    }

    private boolean hasOption(long categoryId) {
        List<BudgetEditorViewModel.Option> options = viewModel.getOptions().getValue();
        for (BudgetEditorViewModel.Option o : options) {
            if (o.categoryId == categoryId) return true;
        }
        return false;
    }

    @Test
    public void newBudget_offersTheOverallBudgetAndEveryExpenseCategory() {
        viewModel.start(0L, MARCH_KEY);
        List<BudgetEditorViewModel.Option> options = viewModel.getOptions().getValue();
        assertEquals(9, options.size()); // overall + 8 expense categories, no income categories
        assertEquals(BudgetEntity.OVERALL, options.get(0).categoryId);
        assertNull(options.get(0).name);
        assertEquals(BudgetEntity.OVERALL, viewModel.getForm().getValue().categoryId);
    }

    @Test
    public void categoriesThatAlreadyHaveABudgetThisMonth_areNotOffered() {
        repository.setBudgets(budget(1, MARCH_KEY, FOOD, 10_000), budget(2, MARCH_KEY, BudgetEntity.OVERALL, 90_000),
                budget(3, 202602, TRANSPORT, 5_000)); // another month: does not block
        viewModel.start(0L, MARCH_KEY);
        assertFalse(hasOption(FOOD));
        assertFalse(hasOption(BudgetEntity.OVERALL));
        assertTrue(hasOption(TRANSPORT));
        assertTrue(hasOption(BILLS));
    }

    @Test
    public void whenTheSelectedCategoryIsTaken_theSelectionMovesToAFreeOne() {
        repository.setBudgets(budget(2, MARCH_KEY, BudgetEntity.OVERALL, 90_000));
        viewModel.start(0L, MARCH_KEY);
        long chosen = viewModel.getForm().getValue().categoryId;
        assertTrue(hasOption(chosen));
        assertTrue(chosen != BudgetEntity.OVERALL);
    }

    @Test
    public void save_createsTheBudgetForThatMonthAndCategory() {
        viewModel.start(0L, MARCH_KEY);
        viewModel.setCategory(FOOD);
        viewModel.setLimitText("1 500");
        viewModel.save();
        BudgetEntity saved = repository.savedBudgets.get(0);
        assertEquals(MARCH_KEY, saved.month);
        assertEquals(FOOD, saved.categoryId);
        assertEquals(150_000, saved.limitMinor);
        assertTrue(closed);
    }

    @Test
    public void save_withABadLimit_showsTheError() {
        viewModel.start(0L, MARCH_KEY);
        viewModel.setLimitText("");
        viewModel.save();
        assertEquals(AmountError.EMPTY, viewModel.getLimitError().getValue());
        viewModel.setLimitText("0");
        viewModel.save();
        assertEquals(AmountError.ZERO, viewModel.getLimitError().getValue());
        assertTrue(repository.savedBudgets.isEmpty());
        viewModel.setLimitText("10");
        assertNull(viewModel.getLimitError().getValue());
    }

    @Test
    public void aDuplicate_isReportedWithoutClosing() {
        repository.setBudgets(budget(1, MARCH_KEY, FOOD, 10_000));
        viewModel.start(0L, MARCH_KEY);
        viewModel.setCategory(FOOD); // simulates a stale choice
        viewModel.setLimitText("50");
        viewModel.save();
        assertEquals(Integer.valueOf(R.string.error_budget_exists), message);
        assertFalse(closed);
    }

    @Test
    public void editing_loadsTheBudget_keepsItsCategory_andChangesOnlyTheLimit() {
        repository.setBudgets(budget(4, MARCH_KEY, FOOD, 10_000));
        viewModel.start(4L, 0);
        assertTrue(viewModel.isEditing().getValue());
        assertEquals(MARCH_KEY, viewModel.getMonth());
        assertEquals(1, viewModel.getOptions().getValue().size());
        assertEquals("100.00", viewModel.getForm().getValue().limitText);
        viewModel.setLimitText("250");
        viewModel.save();
        BudgetEntity saved = repository.savedBudgets.get(0);
        assertEquals(4, saved.id);
        assertEquals(FOOD, saved.categoryId);
        assertEquals(25_000, saved.limitMinor);
    }

    @Test
    public void editingAMissingBudget_closesWithAMessage() {
        viewModel.start(99L, 0);
        assertTrue(closed);
        assertEquals(Integer.valueOf(R.string.error_budget_not_found), message);
    }

    @Test
    public void delete_removesTheBudget() {
        repository.setBudgets(budget(4, MARCH_KEY, FOOD, 10_000));
        viewModel.start(4L, 0);
        viewModel.delete();
        assertEquals(4L, (long) repository.deletedBudgets.get(0));
        assertTrue(closed);
    }
}
