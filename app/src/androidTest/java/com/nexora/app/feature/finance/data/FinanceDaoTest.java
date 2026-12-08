package com.nexora.app.feature.finance.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.nexora.app.core.database.NexoraDatabase;
import com.nexora.app.feature.finance.domain.TransactionType;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.UUID;

/** Room behaviour the Finance rules rely on: exact sums, uniqueness, and the category foreign key. */
@RunWith(AndroidJUnit4.class)
public class FinanceDaoTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutor = new InstantTaskExecutorRule();

    private NexoraDatabase db;
    private FinanceDao dao;
    private long food;
    private long bills;
    private long salary;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, NexoraDatabase.class).build();
        dao = db.financeDao();
        food = insertCategory("Food", TransactionType.EXPENSE);
        bills = insertCategory("Bills", TransactionType.EXPENSE);
        salary = insertCategory("Salary", TransactionType.INCOME);
    }

    @After
    public void tearDown() {
        db.close();
    }

    private long insertCategory(String name, TransactionType type) {
        FinanceCategoryEntity c = new FinanceCategoryEntity();
        c.name = name;
        c.type = type;
        db.getOpenHelper().getWritableDatabase().execSQL(
                "INSERT INTO finance_category (name, type, iconKey, colorKey, isDefault) VALUES ('"
                        + name + "', '" + type.name() + "', '', '', 1)");
        for (FinanceCategoryEntity stored : dao.getCategories()) {
            if (stored.name.equals(name) && stored.type == type) return stored.id;
        }
        throw new AssertionError("category not inserted");
    }

    private long insertTransaction(TransactionType type, long amount, long categoryId, int date) {
        FinanceTransactionEntity t = new FinanceTransactionEntity();
        t.uuid = UUID.randomUUID().toString();
        t.type = type;
        t.amountMinor = amount;
        t.categoryId = categoryId;
        t.date = date;
        t.createdAt = 1L;
        t.updatedAt = 1L;
        return dao.insertTransaction(t);
    }

    private BudgetEntity budget(int month, long categoryId, long limit) {
        BudgetEntity b = new BudgetEntity();
        b.month = month;
        b.categoryId = categoryId;
        b.limitMinor = limit;
        return b;
    }

    @Test
    public void transactions_roundTrip_andAreOrderedNewestDayFirst() throws Exception {
        long older = insertTransaction(TransactionType.EXPENSE, 1_250, food, 20_000);
        long newer = insertTransaction(TransactionType.INCOME, 500_000, salary, 20_005);
        FinanceTransactionEntity stored = dao.getTransaction(older);
        assertEquals(1_250, stored.amountMinor);
        assertEquals(TransactionType.EXPENSE, stored.type);
        assertEquals(food, stored.categoryId);
        assertEquals(newer, await(dao.observeTransactions()).get(0).id);
    }

    @Test
    public void sumExpenses_isExact_includesBothEnds_andIgnoresIncome() {
        insertTransaction(TransactionType.EXPENSE, 1, food, 20_000);   // first day
        insertTransaction(TransactionType.EXPENSE, 2, bills, 20_030);  // last day
        insertTransaction(TransactionType.EXPENSE, 4, food, 19_999);   // before
        insertTransaction(TransactionType.EXPENSE, 8, food, 20_031);   // after
        insertTransaction(TransactionType.INCOME, 1_000, salary, 20_010);
        assertEquals(3, dao.sumExpenses(20_000, 20_030));
        assertEquals(1, dao.sumExpensesForCategory(20_000, 20_030, food));
        assertEquals(2, dao.sumExpensesForCategory(20_000, 20_030, bills));
        assertEquals(0, dao.sumExpenses(30_000, 30_030));
    }

    @Test
    public void sums_doNotDriftOverManySmallAmounts() {
        for (int i = 0; i < 300; i++) {
            insertTransaction(TransactionType.EXPENSE, 1, food, 20_000 + (i % 20)); // 300 x 0.01
        }
        assertEquals(300, dao.sumExpenses(20_000, 20_030));
    }

    @Test
    public void aBudget_isUniquePerMonthAndCategory() {
        dao.insertBudget(budget(202603, food, 50_000));
        dao.insertBudget(budget(202604, food, 50_000));        // another month: fine
        dao.insertBudget(budget(202603, bills, 20_000));       // another category: fine
        dao.insertBudget(budget(202603, BudgetEntity.OVERALL, 90_000));
        try {
            dao.insertBudget(budget(202603, food, 1));
            fail("expected a unique constraint violation");
        } catch (SQLiteConstraintException expected) {
            // one budget per category and month
        }
        assertEquals(3, dao.getBudgetsForMonth(202603).size());
    }

    @Test
    public void aTransactionMustReferenceARealCategory() {
        try {
            insertTransaction(TransactionType.EXPENSE, 100, 99_999, 20_000);
            fail("expected a foreign key violation");
        } catch (SQLiteConstraintException expected) {
            // the foreign key is enforced
        }
    }

    @Test
    public void aCategoryInUse_cannotBeDeleted() {
        insertTransaction(TransactionType.EXPENSE, 100, food, 20_000);
        try {
            db.getOpenHelper().getWritableDatabase().execSQL("DELETE FROM finance_category WHERE id = " + food);
            fail("expected a restrict violation");
        } catch (SQLiteConstraintException expected) {
            // RESTRICT keeps history intact
        }
    }

    @Test
    public void deletingATransaction_removesOnlyIt() {
        long a = insertTransaction(TransactionType.EXPENSE, 100, food, 20_000);
        long b = insertTransaction(TransactionType.EXPENSE, 200, food, 20_001);
        dao.deleteTransaction(a);
        assertNull(dao.getTransaction(a));
        assertNotNull(dao.getTransaction(b));
        assertEquals(1, dao.countTransactions());
    }

    @Test
    public void budgetAlertLevel_isPersisted() {
        long id = dao.insertBudget(budget(202603, food, 50_000));
        BudgetEntity b = dao.getBudget(id);
        b.lastAlertLevel = 2;
        dao.updateBudget(b);
        assertEquals(2, dao.getBudget(id).lastAlertLevel);
    }

    private static <T> T await(androidx.lifecycle.LiveData<T> liveData) throws InterruptedException {
        java.util.concurrent.atomic.AtomicReference<T> value = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        androidx.lifecycle.Observer<T> observer = v -> {
            value.set(v);
            latch.countDown();
        };
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .runOnMainSync(() -> liveData.observeForever(observer));
        org.junit.Assert.assertTrue(latch.await(5, java.util.concurrent.TimeUnit.SECONDS));
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .runOnMainSync(() -> liveData.removeObserver(observer));
        return value.get();
    }
}
