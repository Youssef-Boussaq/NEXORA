package com.nexora.app.feature.finance.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.database.NexoraDatabase;
import com.nexora.app.core.time.Clock;
import com.nexora.app.feature.finance.domain.AccountBalance;
import com.nexora.app.feature.finance.domain.AccountType;
import com.nexora.app.feature.finance.domain.TransactionType;
import com.nexora.app.feature.tasks.domain.RecurrenceType;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** The Finance+ rules against a real in-memory database: accounts, transfers, goals, repeats and categories. */
@RunWith(AndroidJUnit4.class)
public class FinancePlusRepositoryTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutor = new InstantTaskExecutorRule();

    private static final LocalDate TODAY = LocalDate.of(2026, 3, 16);

    private NexoraDatabase db;
    private DefaultFinancePlusRepository plus;
    private DefaultFinanceRepository finance;
    private final List<String> reminders = new ArrayList<>();
    private LocalDate today = TODAY;
    private long food;
    private long salary;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, NexoraDatabase.class)
                .addCallback(new androidx.room.RoomDatabase.Callback() {
                    @Override
                    public void onCreate(@NonNull androidx.sqlite.db.SupportSQLiteDatabase sqlite) {
                        AccountSeed.insertDefault(sqlite);
                    }
                }).build();
        Clock clock = new Clock() {
            @Override public long nowMillis() { return today.atTime(9, 0).atZone(zone()).toInstant().toEpochMilli(); }
            @NonNull @Override public ZoneId zone() { return ZoneId.of("UTC"); }
        };
        AppExecutors executors = new AppExecutors(Executors.newSingleThreadExecutor(), Runnable::run);
        finance = new DefaultFinanceRepository(db.financeDao(), db.userProfileDao(), executors, clock,
                (id, name, level, spent, limit) -> { });
        plus = new DefaultFinancePlusRepository(db.financePlusDao(), db.userProfileDao(), finance, executors, clock,
                (id, name, amount, due, daysLeft) -> reminders.add(name + ":" + daysLeft));
        food = category("Food", TransactionType.EXPENSE);
        salary = category("Salary", TransactionType.INCOME);
    }

    @After
    public void tearDown() {
        db.close();
    }

    private long category(String name, TransactionType type) {
        FinanceCategoryEntity c = new FinanceCategoryEntity();
        c.name = name;
        c.type = type;
        return db.financePlusDao().insertCategory(c);
    }

    /** Raw types on purpose: the callback type differs per call and lambdas cannot infer it. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private Result await(Consumer<ResultCallback> call) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        Object[] box = new Object[1];
        call.accept(r -> {
            box[0] = r;
            done.countDown();
        });
        assertTrue(done.await(5, TimeUnit.SECONDS));
        return (Result) box[0];
    }

    private long account(String name) throws Exception {
        AccountEntity a = new AccountEntity();
        a.name = name;
        a.type = AccountType.BANK;
        a.openingBalanceMinor = 10_000;
        Result r = await(cb -> plus.saveAccount(a, cb));
        assertTrue(r.isSuccess());
        return (Long) r.getValue();
    }

    private FinanceException failure(Result result) {
        assertFalse(result.isSuccess());
        return (FinanceException) result.getError();
    }

    @Test
    public void accounts_areNamed_andTheMainOneStays() throws Exception {
        assertEquals(1, db.financePlusDao().getAccounts().size());
        long bank = account("  Bank  ");
        assertEquals("Bank", db.financePlusDao().getAccount(bank).name);
        AccountEntity blank = new AccountEntity();
        blank.name = "  ";
        assertEquals(FinanceException.Reason.INVALID, failure(await(cb -> plus.saveAccount(blank, cb))).getReason());

        assertEquals(FinanceException.Reason.PROTECTED,
                failure(await(cb -> plus.deleteAccount(AccountEntity.DEFAULT_ID, cb))).getReason());
        assertTrue(await(cb -> plus.deleteAccount(bank, cb)).isSuccess());
        assertEquals(1, db.financePlusDao().getAccounts().size());
    }

    @Test
    public void anAccountInUse_cannotBeDeleted() throws Exception {
        long bank = account("Bank");
        FinanceTransactionEntity t = new FinanceTransactionEntity();
        t.uuid = "u1";
        t.type = TransactionType.EXPENSE;
        t.amountMinor = 500;
        t.categoryId = food;
        t.accountId = bank;
        t.date = (int) TODAY.toEpochDay();
        assertTrue(await(cb -> finance.saveTransaction(t, cb)).isSuccess());
        assertEquals(FinanceException.Reason.IN_USE, failure(await(cb -> plus.deleteAccount(bank, cb))).getReason());
    }

    @Test
    public void transfers_validateTheirAccountsAmountAndDate() throws Exception {
        long bank = account("Bank");
        TransferEntity ok = new TransferEntity();
        ok.fromAccountId = AccountEntity.DEFAULT_ID;
        ok.toAccountId = bank;
        ok.amountMinor = 2_500;
        ok.date = (int) TODAY.toEpochDay();
        assertTrue(await(cb -> plus.saveTransfer(ok, cb)).isSuccess());

        TransferEntity same = ok.copy();
        same.toAccountId = AccountEntity.DEFAULT_ID;
        assertEquals(FinanceException.Reason.INVALID, failure(await(cb -> plus.saveTransfer(same, cb))).getReason());
        TransferEntity zero = ok.copy();
        zero.amountMinor = 0;
        assertEquals(FinanceException.Reason.INVALID, failure(await(cb -> plus.saveTransfer(zero, cb))).getReason());
        TransferEntity future = ok.copy();
        future.date = (int) TODAY.plusDays(1).toEpochDay();
        assertEquals(FinanceException.Reason.INVALID, failure(await(cb -> plus.saveTransfer(future, cb))).getReason());
        TransferEntity ghost = ok.copy();
        ghost.toAccountId = 999;
        assertEquals(FinanceException.Reason.INVALID, failure(await(cb -> plus.saveTransfer(ghost, cb))).getReason());

        // Balances: the main account opens at 0 here, the bank at 100.00.
        List<AccountBalance> balances = AccountBalance.of(db.financePlusDao().getAccounts(),
                new ArrayList<>(), db.financePlusDao().getTransfers());
        assertEquals(-2_500, balances.get(0).balanceMinor);
        assertEquals(12_500, balances.get(1).balanceMinor);
        assertEquals(10_000, AccountBalance.total(balances));
    }

    @Test
    public void goals_neverGoBelowZero_andKeepWhatWasSaved() throws Exception {
        SavingsGoalEntity goal = new SavingsGoalEntity();
        goal.name = "Trip";
        goal.targetMinor = 100_000;
        goal.savedMinor = 99; // ignored on creation
        long id = (Long) await(cb -> plus.saveGoal(goal, cb)).getValue();
        assertEquals(0, db.financePlusDao().getGoal(id).savedMinor);
        assertTrue(await(cb -> plus.adjustGoal(id, 30_000, cb)).isSuccess());
        assertTrue(await(cb -> plus.adjustGoal(id, -50_000, cb)).isSuccess());
        assertEquals(0, db.financePlusDao().getGoal(id).savedMinor);
        assertTrue(await(cb -> plus.adjustGoal(id, 7_000, cb)).isSuccess());

        SavingsGoalEntity edit = db.financePlusDao().getGoal(id);
        edit.name = "Big trip";
        edit.targetMinor = 200_000;
        edit.savedMinor = 1; // editing must not overwrite the saved amount
        assertTrue(await(cb -> plus.saveGoal(edit, cb)).isSuccess());
        assertEquals(7_000, db.financePlusDao().getGoal(id).savedMinor);
        assertEquals("Big trip", db.financePlusDao().getGoal(id).name);

        SavingsGoalEntity bad = new SavingsGoalEntity();
        bad.name = "No target";
        assertEquals(FinanceException.Reason.INVALID, failure(await(cb -> plus.saveGoal(bad, cb))).getReason());
    }

    private RecurringEntity rent(LocalDate next) {
        RecurringEntity r = new RecurringEntity();
        r.type = TransactionType.EXPENSE;
        r.amountMinor = 300_000;
        r.categoryId = food;
        r.note = "Rent";
        r.recurrenceType = RecurrenceType.MONTHLY;
        r.nextDate = (int) next.toEpochDay();
        r.remindDaysBefore = 3;
        return r;
    }

    @Test
    public void aDueRepeat_isPostedOnce_andMovesToNextMonth() throws Exception {
        long id = (Long) await(cb -> plus.saveRecurring(rent(TODAY), cb)).getValue();
        FinancePlusRepository.ProcessResult first = plus.processDueBlocking(TODAY);
        assertEquals(1, first.posted);
        assertEquals(1, db.financeDao().countTransactions());
        assertEquals((int) LocalDate.of(2026, 4, 16).toEpochDay(), db.financePlusDao().getRecurring(id).nextDate);

        assertEquals(0, plus.processDueBlocking(TODAY).posted); // running again does not duplicate
        assertEquals(1, db.financeDao().countTransactions());
    }

    @Test
    public void aLongAbsence_catchesUpEveryMonth() throws Exception {
        await(cb -> plus.saveRecurring(rent(LocalDate.of(2026, 1, 16)), cb));
        assertEquals(3, plus.processDueBlocking(TODAY).posted); // Jan 16, Feb 16, Mar 16
        assertEquals(3, db.financeDao().countTransactions());
    }

    @Test
    public void theReminder_isSentOnce_insideTheWindow() throws Exception {
        long id = (Long) await(cb -> plus.saveRecurring(rent(TODAY.plusDays(3)), cb)).getValue();
        assertEquals(0, plus.processDueBlocking(TODAY.minusDays(1)).reminders); // 4 days away
        assertEquals(1, plus.processDueBlocking(TODAY).reminders);
        assertEquals(0, plus.processDueBlocking(TODAY).reminders); // not twice for the same due date
        assertEquals(1, reminders.size());
        assertEquals("Rent:3", reminders.get(0));

        // Editing the date re-arms the reminder.
        RecurringEntity moved = db.financePlusDao().getRecurring(id);
        moved.nextDate = (int) TODAY.plusDays(2).toEpochDay();
        assertTrue(await(cb -> plus.saveRecurring(moved, cb)).isSuccess());
        assertEquals(1, plus.processDueBlocking(TODAY).reminders);
    }

    @Test
    public void aPausedRepeat_doesNothing_andResumingSkipsTheMissedOnes() throws Exception {
        RecurringEntity r = rent(LocalDate.of(2026, 1, 16));
        long id = (Long) await(cb -> plus.saveRecurring(r, cb)).getValue();
        assertTrue(await(cb -> plus.setRecurringActive(id, false, cb)).isSuccess());
        assertEquals(0, plus.processDueBlocking(TODAY).posted);
        assertTrue(await(cb -> plus.setRecurringActive(id, true, cb)).isSuccess());
        assertEquals((int) TODAY.toEpochDay(), db.financePlusDao().getRecurring(id).nextDate); // the 16th, not January
        assertEquals(1, plus.processDueBlocking(TODAY).posted);
    }

    @Test
    public void aRepeat_needsAMatchingCategory() throws Exception {
        RecurringEntity wrongType = rent(TODAY);
        wrongType.type = TransactionType.INCOME; // food is an expense category
        assertEquals(FinanceException.Reason.INVALID, failure(await(cb -> plus.saveRecurring(wrongType, cb))).getReason());
        RecurringEntity pay = rent(TODAY);
        pay.type = TransactionType.INCOME;
        pay.categoryId = salary;
        assertTrue(await(cb -> plus.saveRecurring(pay, cb)).isSuccess());
    }

    @Test
    public void categories_haveUniqueNames_andOnlyUnusedCustomOnesAreDeleted() throws Exception {
        FinanceCategoryEntity pets = new FinanceCategoryEntity();
        pets.name = " Pets ";
        pets.type = TransactionType.EXPENSE;
        pets.iconKey = "home";
        pets.colorKey = "teal";
        long id = (Long) await(cb -> plus.saveCategory(pets, cb)).getValue();
        assertEquals("Pets", db.financePlusDao().getCategory(id).name);

        FinanceCategoryEntity twin = new FinanceCategoryEntity();
        twin.name = "pets";
        twin.type = TransactionType.EXPENSE;
        assertEquals(FinanceException.Reason.DUPLICATE, failure(await(cb -> plus.saveCategory(twin, cb))).getReason());

        FinanceCategoryEntity restyle = db.financePlusDao().getCategory(id);
        restyle.colorKey = "red";
        restyle.type = TransactionType.INCOME; // a type change is ignored: its transactions rely on it
        assertTrue(await(cb -> plus.saveCategory(restyle, cb)).isSuccess());
        assertEquals("red", db.financePlusDao().getCategory(id).colorKey);
        assertEquals(TransactionType.EXPENSE, db.financePlusDao().getCategory(id).type);

        RecurringEntity uses = rent(TODAY.plusDays(10));
        uses.categoryId = id;
        assertTrue(await(cb -> plus.saveRecurring(uses, cb)).isSuccess());
        assertEquals(FinanceException.Reason.IN_USE, failure(await(cb -> plus.deleteCategory(id, cb))).getReason());

        long spare = (Long) await(cb -> {
            FinanceCategoryEntity c = new FinanceCategoryEntity();
            c.name = "Spare";
            c.type = TransactionType.EXPENSE;
            plus.saveCategory(c, cb);
        }).getValue();
        assertTrue(await(cb -> plus.deleteCategory(spare, cb)).isSuccess());
    }
}
