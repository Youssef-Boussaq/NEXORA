package com.nexora.app.feature.finance.data;

import static com.nexora.app.feature.finance.TestFinance.BILLS;
import static com.nexora.app.feature.finance.TestFinance.FOOD;
import static com.nexora.app.feature.finance.TestFinance.MARCH_KEY;
import static com.nexora.app.feature.finance.TestFinance.SALARY;
import static com.nexora.app.feature.finance.TestFinance.TODAY_EPOCH;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.time.FakeClock;
import com.nexora.app.feature.finance.TestFinance;
import com.nexora.app.feature.finance.domain.BudgetEvaluator;
import com.nexora.app.feature.finance.domain.TransactionType;
import com.nexora.app.feature.settings.data.UserProfileDao;
import com.nexora.app.feature.settings.data.UserProfileEntity;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;

/** Repository rules with an in-memory DAO: ids, timestamps, validation and (above all) budget alert de-duplication. */
public class DefaultFinanceRepositoryTest {

    private static final class DirectExecutorService extends AbstractExecutorService {
        @Override public void shutdown() { }
        @Override public List<Runnable> shutdownNow() { return new ArrayList<>(); }
        @Override public boolean isShutdown() { return false; }
        @Override public boolean isTerminated() { return false; }
        @Override public boolean awaitTermination(long timeout, TimeUnit unit) { return true; }
        @Override public void execute(Runnable command) { command.run(); }
    }

    /** Mimics Room: auto ids, and a unique (month, categoryId) index on budgets. */
    private static final class InMemoryFinanceDao implements FinanceDao {
        final TreeMap<Long, FinanceTransactionEntity> transactions = new TreeMap<>();
        final TreeMap<Long, BudgetEntity> budgets = new TreeMap<>();
        final List<FinanceCategoryEntity> categories = TestFinance.categories();
        long nextTransactionId = 1;
        long nextBudgetId = 1;

        @Override public LiveData<List<FinanceTransactionEntity>> observeTransactions() { return new MutableLiveData<>(new ArrayList<>(transactions.values())); }
        @Override public FinanceTransactionEntity getTransaction(long id) { FinanceTransactionEntity t = transactions.get(id); return t == null ? null : t.copy(); }
        @Override public long insertTransaction(FinanceTransactionEntity t) { long id = nextTransactionId++; FinanceTransactionEntity c = t.copy(); c.id = id; transactions.put(id, c); return id; }
        @Override public int updateTransaction(FinanceTransactionEntity t) { transactions.put(t.id, t.copy()); return 1; }
        @Override public int deleteTransaction(long id) { return transactions.remove(id) == null ? 0 : 1; }
        @Override public int countTransactions() { return transactions.size(); }
        @Override public LiveData<Long> observeOtherAccountsOpening() { return new MutableLiveData<>(0L); }
        @Override public LiveData<List<FinanceCategoryEntity>> observeCategories() { return new MutableLiveData<>(categories); }
        @Override public List<FinanceCategoryEntity> getCategories() { return categories; }
        @Override public LiveData<List<BudgetEntity>> observeBudgets() { return new MutableLiveData<>(new ArrayList<>(budgets.values())); }
        @Override public BudgetEntity getBudget(long id) { BudgetEntity b = budgets.get(id); return b == null ? null : b.copy(); }
        @Override public List<BudgetEntity> getBudgetsForMonth(int month) {
            List<BudgetEntity> result = new ArrayList<>();
            for (BudgetEntity b : budgets.values()) if (b.month == month) result.add(b.copy());
            return result;
        }
        @Override public long insertBudget(BudgetEntity b) {
            for (BudgetEntity other : budgets.values()) {
                if (other.month == b.month && other.categoryId == b.categoryId) {
                    throw new IllegalStateException("UNIQUE constraint failed: budget.month, budget.categoryId");
                }
            }
            long id = nextBudgetId++;
            BudgetEntity c = b.copy();
            c.id = id;
            budgets.put(id, c);
            return id;
        }
        @Override public int updateBudget(BudgetEntity b) { budgets.put(b.id, b.copy()); return 1; }
        @Override public int deleteBudget(long id) { return budgets.remove(id) == null ? 0 : 1; }
        @Override public long sumExpenses(int start, int end) {
            long sum = 0;
            for (FinanceTransactionEntity t : transactions.values()) {
                if (t.type == TransactionType.EXPENSE && t.date >= start && t.date <= end) sum += t.amountMinor;
            }
            return sum;
        }
        @Override public long sumExpensesForCategory(int start, int end, long categoryId) {
            long sum = 0;
            for (FinanceTransactionEntity t : transactions.values()) {
                if (t.type == TransactionType.EXPENSE && t.categoryId == categoryId && t.date >= start && t.date <= end) {
                    sum += t.amountMinor;
                }
            }
            return sum;
        }
    }

    private static final class InMemoryProfileDao implements UserProfileDao {
        UserProfileEntity profile;
        @Override public LiveData<UserProfileEntity> observe() { return new MutableLiveData<>(profile); }
        @Override public UserProfileEntity get() { return profile; }
        @Override public void upsert(UserProfileEntity p) { profile = p; }
    }

    private static final class Alert {
        final long budgetId;
        final String category;
        final int level;
        final long spent;
        Alert(long budgetId, String category, int level, long spent) {
            this.budgetId = budgetId;
            this.category = category;
            this.level = level;
            this.spent = spent;
        }
    }

    private InMemoryFinanceDao dao;
    private InMemoryProfileDao profileDao;
    private FakeClock clock;
    private final List<Alert> alerts = new ArrayList<>();
    private DefaultFinanceRepository repository;

    @Before
    public void setUp() {
        dao = new InMemoryFinanceDao();
        profileDao = new InMemoryProfileDao();
        clock = FakeClock.mondayMorning();
        repository = new DefaultFinanceRepository(dao, profileDao,
                new AppExecutors(new DirectExecutorService(), Runnable::run), clock,
                (budgetId, category, level, spent, limit) -> alerts.add(new Alert(budgetId, category, level, spent)));
    }

    private long saveExpense(long amount, long category, int dayOffset) {
        return saveTransaction(TestFinance.expense(0, amount, category, dayOffset));
    }

    private long saveTransaction(FinanceTransactionEntity t) {
        t.uuid = "";
        long[] id = {0};
        repository.saveTransaction(t, r -> {
            assertTrue(String.valueOf(r.getError()), r.isSuccess());
            id[0] = r.getValue();
        });
        return id[0];
    }

    private long saveBudget(long category, long limit) {
        long[] id = {0};
        repository.saveBudget(TestFinance.budget(0, MARCH_KEY, category, limit), r -> {
            assertTrue(String.valueOf(r.getError()), r.isSuccess());
            id[0] = r.getValue();
        });
        return id[0];
    }

    // ---- transactions

    @Test
    public void saveTransaction_assignsIdUuidAndTimestamps() {
        long id = saveExpense(1_000, FOOD, 0);
        FinanceTransactionEntity stored = dao.transactions.get(id);
        assertNotEquals(0, id);
        assertFalse(stored.uuid.isEmpty());
        assertEquals(clock.nowMillis(), stored.createdAt);
        assertEquals(clock.nowMillis(), stored.updatedAt);
    }

    @Test
    public void saveTransaction_rejectsAZeroOrNegativeAmount() {
        boolean[] failed = {false, false};
        repository.saveTransaction(TestFinance.expense(0, 0, FOOD, 0), r -> failed[0] = !r.isSuccess());
        repository.saveTransaction(TestFinance.expense(0, -5, FOOD, 0), r -> failed[1] = !r.isSuccess());
        assertTrue(failed[0] && failed[1]);
        assertTrue(dao.transactions.isEmpty());
    }

    @Test
    public void editingATransaction_keepsItsCreationTime_andRefreshesTheUpdateTime() {
        long id = saveExpense(1_000, FOOD, 0);
        long created = dao.transactions.get(id).createdAt;
        clock.advanceMillis(30 * 60_000L);
        FinanceTransactionEntity edit = dao.getTransaction(id);
        edit.amountMinor = 2_500;
        saveTransaction(edit);
        FinanceTransactionEntity stored = dao.transactions.get(id);
        assertEquals(2_500, stored.amountMinor);
        assertEquals(created, stored.createdAt);
        assertEquals(clock.nowMillis(), stored.updatedAt);
    }

    @Test
    public void editingAMissingTransaction_fails() {
        FinanceTransactionEntity ghost = TestFinance.expense(77, 100, FOOD, 0);
        boolean[] failed = {false};
        repository.saveTransaction(ghost, r -> failed[0] = !r.isSuccess());
        assertTrue(failed[0]);
    }

    @Test
    public void saveTransaction_doesNotKeepAReferenceToTheCallersInstance() {
        FinanceTransactionEntity input = TestFinance.expense(0, 500, FOOD, 0);
        long id = saveTransaction(input);
        assertEquals(0, input.id);
        assertTrue(dao.transactions.containsKey(id));
    }

    @Test
    public void deleteTransaction_removesIt() {
        long id = saveExpense(1_000, FOOD, 0);
        repository.deleteTransaction(id, r -> assertTrue(r.isSuccess()));
        assertTrue(dao.transactions.isEmpty());
    }

    // ---- opening balance

    @Test
    public void openingBalance_createsTheProfileRowIfNeeded_andRejectsNegatives() {
        repository.setOpeningBalance(150_000, r -> assertTrue(r.isSuccess()));
        assertEquals(150_000, profileDao.profile.openingBalanceMinor);
        repository.setOpeningBalance(0, r -> assertTrue(r.isSuccess()));
        assertEquals(0, profileDao.profile.openingBalanceMinor);
        boolean[] failed = {false};
        repository.setOpeningBalance(-1, r -> failed[0] = !r.isSuccess());
        assertTrue(failed[0]);
        assertEquals(0, profileDao.profile.openingBalanceMinor);
    }

    // ---- budgets

    @Test
    public void saveBudget_rejectsAZeroLimit_andADuplicateCategoryInTheSameMonth() {
        boolean[] failed = {false, false};
        repository.saveBudget(TestFinance.budget(0, MARCH_KEY, FOOD, 0), r -> failed[0] = !r.isSuccess());
        assertTrue(failed[0]);
        saveBudget(FOOD, 50_000);
        repository.saveBudget(TestFinance.budget(0, MARCH_KEY, FOOD, 90_000), r -> failed[1] = !r.isSuccess());
        assertTrue(failed[1]);
        assertEquals(1, dao.budgets.size());
    }

    @Test
    public void deleteBudget_leavesTransactionsAlone() {
        saveExpense(1_000, FOOD, 0);
        long budget = saveBudget(FOOD, 50_000);
        repository.deleteBudget(budget, r -> assertTrue(r.isSuccess()));
        assertTrue(dao.budgets.isEmpty());
        assertEquals(1, dao.transactions.size());
    }

    // ---- alerts

    @Test
    public void noAlert_whileSpendingIsBelowEightyPercent() {
        saveBudget(FOOD, 100_000);
        saveExpense(79_999, FOOD, 0);
        assertTrue(alerts.isEmpty());
    }

    @Test
    public void crossingEightyPercent_alertsOnce_withTheWarningLevel() {
        long budget = saveBudget(FOOD, 100_000);
        saveExpense(80_000, FOOD, 0);
        assertEquals(1, alerts.size());
        assertEquals(budget, alerts.get(0).budgetId);
        assertEquals("Food", alerts.get(0).category);
        assertEquals(BudgetEvaluator.LEVEL_WARNING, alerts.get(0).level);
        assertEquals(80_000, alerts.get(0).spent);
    }

    @Test
    public void furtherSpendingAtTheSameLevel_doesNotAlertAgain() {
        saveBudget(FOOD, 100_000);
        saveExpense(80_000, FOOD, 0);
        saveExpense(5_000, FOOD, 0);
        saveExpense(5_000, FOOD, -1);
        assertEquals(1, alerts.size());
    }

    @Test
    public void passingTheLimit_alertsAgain_withTheExceededLevel() {
        saveBudget(FOOD, 100_000);
        saveExpense(85_000, FOOD, 0);
        saveExpense(20_000, FOOD, 0);
        assertEquals(2, alerts.size());
        assertEquals(BudgetEvaluator.LEVEL_EXCEEDED, alerts.get(1).level);
        assertEquals(105_000, alerts.get(1).spent);
    }

    @Test
    public void jumpingStraightPastTheLimit_alertsOnce_asExceeded() {
        saveBudget(FOOD, 100_000);
        saveExpense(150_000, FOOD, 0);
        assertEquals(1, alerts.size());
        assertEquals(BudgetEvaluator.LEVEL_EXCEEDED, alerts.get(0).level);
    }

    @Test
    public void deletingTheOverspend_thenOverspendingAgain_alertsAgain() {
        saveBudget(FOOD, 100_000);
        long big = saveExpense(120_000, FOOD, 0);
        assertEquals(1, alerts.size());
        repository.deleteTransaction(big, r -> assertTrue(r.isSuccess()));
        assertEquals(1, alerts.size()); // lowering never alerts
        saveExpense(120_000, FOOD, 0);
        assertEquals(2, alerts.size());
    }

    @Test
    public void editingTheAmountDown_lowersTheRememberedLevel() {
        long budget = saveBudget(FOOD, 100_000);
        long id = saveExpense(120_000, FOOD, 0);
        FinanceTransactionEntity edit = dao.getTransaction(id);
        edit.amountMinor = 10_000;
        saveTransaction(edit);
        assertEquals(BudgetEvaluator.LEVEL_OK, dao.budgets.get(budget).lastAlertLevel);
        assertEquals(1, alerts.size());
    }

    @Test
    public void aBudgetCreatedWhenAlreadyOverspent_alertsRightAway() {
        saveExpense(120_000, FOOD, 0);
        saveBudget(FOOD, 100_000);
        assertEquals(1, alerts.size());
        assertEquals(BudgetEvaluator.LEVEL_EXCEEDED, alerts.get(0).level);
    }

    @Test
    public void raisingTheLimit_resetsTheLevel_soItCanAlertAgainLater() {
        long budget = saveBudget(FOOD, 100_000);
        saveExpense(90_000, FOOD, 0);
        assertEquals(1, alerts.size());
        BudgetEntity raised = dao.getBudget(budget);
        raised.limitMinor = 500_000;
        repository.saveBudget(raised, r -> assertTrue(r.isSuccess()));
        assertEquals(BudgetEvaluator.LEVEL_OK, dao.budgets.get(budget).lastAlertLevel);
        saveExpense(400_000, FOOD, 0);
        assertEquals(2, alerts.size());
    }

    @Test
    public void incomeNeverCountsTowardsABudget() {
        saveBudget(BudgetEntity.OVERALL, 100_000);
        saveTransaction(TestFinance.income(0, 900_000, SALARY, 0));
        assertTrue(alerts.isEmpty());
    }

    @Test
    public void overallBudget_countsEveryCategory_andHasNoCategoryName() {
        saveBudget(BudgetEntity.OVERALL, 100_000);
        saveExpense(50_000, FOOD, 0);
        saveExpense(40_000, BILLS, 0);
        assertEquals(1, alerts.size());
        assertNull(alerts.get(0).category);
        assertEquals(90_000, alerts.get(0).spent);
    }

    @Test
    public void aCategoryBudget_ignoresOtherCategories_andOtherMonths() {
        saveBudget(FOOD, 100_000);
        saveExpense(99_000, BILLS, 0);
        saveExpense(99_000, FOOD, -60); // January, not the budget's month
        assertTrue(alerts.isEmpty());
    }

    @Test
    public void movingATransactionOutOfAMonth_relaxesThatMonthsBudget() {
        long budget = saveBudget(FOOD, 100_000);
        long id = saveExpense(120_000, FOOD, 0);
        FinanceTransactionEntity edit = dao.getTransaction(id);
        edit.date = (int) TODAY_EPOCH - 60; // two months back
        saveTransaction(edit);
        assertEquals(BudgetEvaluator.LEVEL_OK, dao.budgets.get(budget).lastAlertLevel);
    }
}
