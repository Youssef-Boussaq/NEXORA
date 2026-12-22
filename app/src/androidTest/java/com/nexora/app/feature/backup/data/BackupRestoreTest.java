package com.nexora.app.feature.backup.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;

import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.nexora.app.NexoraApp;
import com.nexora.app.TestLock;
import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.core.notification.ReminderScheduler;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.backup.domain.BackupCrypto;
import com.nexora.app.feature.backup.domain.BackupException;
import com.nexora.app.feature.backup.domain.BackupSnapshot;
import com.nexora.app.feature.finance.data.BudgetEntity;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;
import com.nexora.app.feature.finance.domain.TransactionType;
import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.settings.data.UserProfileEntity;
import com.nexora.app.feature.tasks.data.TaskEntity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Backup and restore against the real database: nothing may be lost, and a bad backup may change nothing. */
@RunWith(AndroidJUnit4.class)
public class BackupRestoreTest {

    /** Remembers which alarms were set and cancelled. */
    private static final class RecordingScheduler implements ReminderScheduler {
        final List<Long> scheduled = new ArrayList<>();
        final List<Long> cancelled = new ArrayList<>();

        @Override public void schedule(long taskId, long triggerAtMillis) { scheduled.add(taskId); }
        @Override public void cancel(long taskId) { cancelled.add(taskId); }
    }

    private AppContainer container;
    private RecordingScheduler scheduler;
    private BackupPrefs prefs;
    private DefaultBackupRepository repository;
    private long taskCategoryId;
    private long expenseCategoryId;

    @Before
    public void start() {
        Context context = ApplicationProvider.getApplicationContext();
        container = NexoraApp.container(context);
        TestLock.reset(container);
        scheduler = new RecordingScheduler();
        prefs = new BackupPrefs(context);
        prefs.setLastBackupAtMillis(0L);
        repository = new DefaultBackupRepository(context, container.database(), scheduler, container.executors(),
                container.clock(), container.themeStore(), prefs, new BackupCrypto(10));
        wipe();
        taskCategoryId = container.database().taskCategoryDao().getAll().get(0).id;
        expenseCategoryId = firstExpenseCategory();
    }

    @After
    public void cleanUp() throws Exception {
        wipe();
        run(() -> container.themeStore().apply("SYSTEM"));
    }

    private void wipe() {
        SupportSQLiteDatabase db = container.database().getOpenHelper().getWritableDatabase();
        for (String table : new String[]{"budget", "transfer", "savings_goal", "recurring_transaction", "transactions", "habit_completion", "habit", "subtask", "task"}) {
            db.execSQL("DELETE FROM " + table);
        }
        db.execSQL("DELETE FROM account WHERE isDefault = 0");
        db.execSQL("DELETE FROM user_profile");
    }

    private static void run(Runnable onMain) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            onMain.run();
            done.countDown();
        });
        done.await(5, TimeUnit.SECONDS);
    }

    private long firstExpenseCategory() {
        for (FinanceCategoryEntity c : container.database().financeDao().getCategories()) {
            if (c.type == TransactionType.EXPENSE) return c.id;
        }
        throw new AssertionError("no expense category");
    }

    private static <T> Result<T> await(java.util.function.Consumer<ResultCallback<T>> call) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Result<T>> out = new AtomicReference<>();
        call.accept(result -> {
            out.set(result);
            done.countDown();
        });
        assertTrue("the operation did not finish", done.await(30, TimeUnit.SECONDS));
        return out.get();
    }

    // ---- sample data ----

    private void fillSampleData() {
        UserProfileEntity profile = new UserProfileEntity();
        profile.displayName = "Sara Écrin";
        profile.openingBalanceMinor = 500_000L;
        profile.themeMode = UserProfileEntity.THEME_DARK;
        profile.createdAt = 10L;
        profile.updatedAt = 20L;
        container.database().userProfileDao().upsert(profile);

        TaskEntity task = new TaskEntity();
        task.uuid = "task-uuid-1";
        task.title = "Pay rent; \"before\" the 5th";
        task.description = "line one\nline two ☕";
        task.categoryId = taskCategoryId;
        task.dueDate = (int) container.clock().today().plusDays(2).toEpochDay();
        task.reminderAt = container.clock().nowMillis() + 24L * 3600 * 1000;
        task.tags = "work,home";
        task.recurrenceType = com.nexora.app.feature.tasks.domain.RecurrenceType.WEEKLY;
        task.recurrenceSeries = "series-1";
        task.createdAt = 1L;
        task.updatedAt = 2L;
        task.id = container.database().taskDao().insert(task);
        for (String title : new String[]{"Step one", "Step two"}) {
            com.nexora.app.feature.tasks.data.SubtaskEntity item = new com.nexora.app.feature.tasks.data.SubtaskEntity();
            item.taskId = task.id;
            item.title = title;
            item.isDone = title.endsWith("one");
            item.sortOrder = title.endsWith("one") ? 0 : 1;
            container.database().subtaskDao().insert(item);
        }

        HabitEntity habit = new HabitEntity();
        habit.uuid = "habit-uuid-1";
        habit.name = "Read";
        habit.startDate = (int) container.clock().today().minusDays(5).toEpochDay();
        habit.createdAt = 1L;
        habit.updatedAt = 2L;
        habit.reminderTime = 450;
        habit.id = container.database().habitDao().insert(habit);
        for (int i = 0; i < 3; i++) {
            HabitCompletionEntity completion = new HabitCompletionEntity();
            completion.habitId = habit.id;
            completion.date = (int) container.clock().today().minusDays(i).toEpochDay();
            completion.count = 1;
            completion.completedAt = 5L + i;
            completion.note = i == 0 ? "good day" : "";
            container.database().habitDao().upsertCompletion(completion);
        }

        FinanceTransactionEntity transaction = new FinanceTransactionEntity();
        transaction.uuid = "tx-uuid-1";
        transaction.type = TransactionType.EXPENSE;
        transaction.amountMinor = 12_345L;
        transaction.categoryId = expenseCategoryId;
        transaction.date = (int) container.clock().today().toEpochDay();
        transaction.note = "=cmd|' /C calc'!A0";
        transaction.createdAt = 3L;
        transaction.updatedAt = 4L;
        transaction.id = container.database().financeDao().insertTransaction(transaction);

        BudgetEntity budget = new BudgetEntity();
        budget.month = com.nexora.app.feature.finance.domain.MonthKey.of(java.time.YearMonth.from(container.clock().today()));
        budget.categoryId = expenseCategoryId;
        budget.limitMinor = 90_000L;
        budget.lastAlertLevel = 1;
        container.database().financeDao().insertBudget(budget);

        // Phase 14: a second account, a transfer, a goal and a repeating bill.
        com.nexora.app.feature.finance.data.FinancePlusDao plus = container.database().financePlusDao();
        com.nexora.app.feature.finance.data.AccountEntity bank = new com.nexora.app.feature.finance.data.AccountEntity();
        bank.name = "Bank \"Attijari\"";
        bank.type = com.nexora.app.feature.finance.domain.AccountType.BANK;
        bank.openingBalanceMinor = 250_000L;
        bank.sortOrder = 1;
        bank.id = plus.insertAccount(bank);
        transaction.accountId = bank.id; // the one transaction belongs to the bank account
        container.database().financeDao().updateTransaction(transaction);
        com.nexora.app.feature.finance.data.TransferEntity transfer = new com.nexora.app.feature.finance.data.TransferEntity();
        transfer.fromAccountId = 1;
        transfer.toAccountId = bank.id;
        transfer.amountMinor = 40_000L;
        transfer.date = (int) container.clock().today().toEpochDay();
        transfer.note = "move";
        plus.insertTransfer(transfer);
        com.nexora.app.feature.finance.data.SavingsGoalEntity goal = new com.nexora.app.feature.finance.data.SavingsGoalEntity();
        goal.name = "Trip";
        goal.targetMinor = 1_000_000L;
        goal.savedMinor = 250_000L;
        goal.targetDate = (int) container.clock().today().plusDays(90).toEpochDay();
        plus.insertGoal(goal);
        com.nexora.app.feature.finance.data.RecurringEntity rent = new com.nexora.app.feature.finance.data.RecurringEntity();
        rent.amountMinor = 300_000L;
        rent.categoryId = expenseCategoryId;
        rent.accountId = bank.id;
        rent.note = "Rent";
        rent.nextDate = (int) container.clock().today().plusDays(5).toEpochDay();
        rent.remindDaysBefore = 3;
        plus.insertRecurring(rent);
    }

    private ByteArrayOutputStream backupTo(char[] password) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Result<BackupSnapshot.Summary> result = await(cb -> repository.createBackup(out, password, cb));
        assertTrue(result.isSuccess());
        return out;
    }

    private BackupSnapshot open(String text, char[] password) throws Exception {
        Result<BackupSnapshot> opened = await(cb -> repository.open(text, password, cb));
        if (!opened.isSuccess()) throw new AssertionError(opened.getError());
        return opened.getValue();
    }

    private Result<Void> restore(BackupSnapshot snapshot) throws Exception {
        return await(cb -> repository.restore(snapshot, cb));
    }

    private void assertSampleData() {
        UserProfileEntity profile = container.database().userProfileDao().get();
        assertNotNull(profile);
        assertEquals("Sara Écrin", profile.displayName);
        assertEquals(500_000L, profile.openingBalanceMinor);
        assertEquals(UserProfileEntity.THEME_DARK, profile.themeMode);

        List<TaskEntity> tasks = container.database().taskDao().getFutureReminders(0L);
        assertEquals(1, tasks.size());
        assertEquals("Pay rent; \"before\" the 5th", tasks.get(0).title);
        assertEquals("line one\nline two ☕", tasks.get(0).description);
        assertEquals("work,home", tasks.get(0).tags);
        assertEquals(com.nexora.app.feature.tasks.domain.RecurrenceType.WEEKLY, tasks.get(0).recurrenceType);
        assertEquals("series-1", tasks.get(0).recurrenceSeries);
        List<com.nexora.app.feature.tasks.data.SubtaskEntity> checklist = container.database().subtaskDao().getForTask(tasks.get(0).id);
        assertEquals(2, checklist.size());
        assertEquals("Step one", checklist.get(0).title);
        assertTrue(checklist.get(0).isDone);
        assertFalse(checklist.get(1).isDone);

        assertEquals(3, countRows("habit_completion"));
        assertEquals(1, countRows("habit"));
        com.nexora.app.feature.habits.data.HabitEntity restoredHabit = container.database().habitDao().getAll().get(0);
        assertEquals(Integer.valueOf(450), restoredHabit.reminderTime);
        assertEquals("good day", container.database().habitDao().getCompletion(restoredHabit.id,
                (int) container.clock().today().toEpochDay()).note);
        assertEquals(1, countRows("budget"));
        assertEquals(2, countRows("account"));
        assertEquals(1, countRows("transfer"));
        assertEquals(1, countRows("savings_goal"));
        assertEquals(1, countRows("recurring_transaction"));
        assertEquals(1, countRows("transactions"));
        assertEquals(1, countRowsWhere("transactions", "accountId <> 1"));
        assertEquals("Bank \"Attijari\"", container.database().financePlusDao().getAccounts().get(1).name);
        assertEquals(12_345L, container.database().financeDao().getTransaction(
                firstId("transactions")).amountMinor);
        assertEquals("=cmd|' /C calc'!A0", container.database().financeDao().getTransaction(
                firstId("transactions")).note);
        assertEquals(1, container.database().financeDao().getBudgetsForMonth(
                com.nexora.app.feature.finance.domain.MonthKey.of(java.time.YearMonth.from(container.clock().today())))
                .get(0).lastAlertLevel);
    }

    private int countRows(String table) {
        try (android.database.Cursor c = container.database().getOpenHelper().getReadableDatabase()
                .query("SELECT COUNT(*) FROM " + table)) {
            c.moveToFirst();
            return c.getInt(0);
        }
    }

    private long firstId(String table) {
        try (android.database.Cursor c = container.database().getOpenHelper().getReadableDatabase()
                .query("SELECT id FROM " + table + " ORDER BY id LIMIT 1")) {
            c.moveToFirst();
            return c.getLong(0);
        }
    }

    // ---- tests ----

    @Test
    public void aBackup_bringsBackEverything_afterTheDataChanged() throws Exception {
        fillSampleData();
        ByteArrayOutputStream file = backupTo(null);
        assertTrue(prefs.lastBackupAtMillis() > 0L);

        // The data changes after the backup...
        wipe();
        TaskEntity other = new TaskEntity();
        other.uuid = "other";
        other.title = "Something new";
        other.categoryId = taskCategoryId;
        other.reminderAt = container.clock().nowMillis() + 3_600_000L;
        other.createdAt = 1L;
        other.updatedAt = 1L;
        other.id = container.database().taskDao().insert(other);

        // ...and restoring puts the backup's data back.
        BackupSnapshot snapshot = open(new String(file.toByteArray(), StandardCharsets.UTF_8), null);
        assertEquals(1, snapshot.summary().tasks);
        assertEquals(1, snapshot.summary().habits);
        assertTrue(restore(snapshot).isSuccess());

        assertSampleData();
        assertTrue("the new task's alarm is cancelled", scheduler.cancelled.contains(other.id));
        long restoredTaskId = container.database().taskDao().getFutureReminders(0L).get(0).id;
        assertTrue("the restored task's alarm is set", scheduler.scheduled.contains(restoredTaskId));
        assertFalse(countRowsWhere("task", "title = 'Something new'") > 0);
    }

    private int countRowsWhere(String table, String where) {
        try (android.database.Cursor c = container.database().getOpenHelper().getReadableDatabase()
                .query("SELECT COUNT(*) FROM " + table + " WHERE " + where)) {
            c.moveToFirst();
            return c.getInt(0);
        }
    }

    @Test
    public void aPasswordProtectedBackup_needsItsPassword() throws Exception {
        fillSampleData();
        String file = new String(backupTo("correct horse".toCharArray()).toByteArray(), StandardCharsets.UTF_8);
        assertFalse("the file must not show the data", file.contains("Pay rent"));
        assertFalse(file.contains("Sara"));

        Result<BackupSnapshot> none = await(cb -> repository.open(file, null, cb));
        assertEquals(BackupException.Reason.PASSWORD_REQUIRED, ((BackupException) none.getError()).getReason());
        Result<BackupSnapshot> wrong = await(cb -> repository.open(file, "wrong password".toCharArray(), cb));
        assertEquals(BackupException.Reason.WRONG_PASSWORD, ((BackupException) wrong.getError()).getReason());

        BackupSnapshot snapshot = open(file, "correct horse".toCharArray());
        wipe();
        assertTrue(restore(snapshot).isSuccess());
        assertSampleData();
    }

    @Test
    public void aBackupThatPointsToMissingData_changesNothing() throws Exception {
        fillSampleData();
        String file = new String(backupTo(null).toByteArray(), StandardCharsets.UTF_8);
        BackupSnapshot broken = open(file, null);
        broken.tables.get("transactions").get(0).put("categoryId", 987_654L); // a category that does not exist

        // add a marker that a successful restore would erase
        TaskEntity marker = new TaskEntity();
        marker.uuid = "marker";
        marker.title = "marker";
        marker.categoryId = taskCategoryId;
        marker.createdAt = 1L;
        marker.updatedAt = 1L;
        container.database().taskDao().insert(marker);

        Result<Void> result = restore(broken);
        assertFalse(result.isSuccess());
        assertEquals(1, countRowsWhere("task", "title = 'marker'")); // the current data is untouched
        assertEquals(2, countRows("task"));
        assertEquals(1, countRows("transactions"));
        assertEquals(1, countRows("habit"));
        assertTrue("alarms of untouched data stay", scheduler.cancelled.isEmpty());
    }

    @Test
    public void badRows_areRefusedBeforeAnythingIsDeleted() throws Exception {
        fillSampleData();
        String file = new String(backupTo(null).toByteArray(), StandardCharsets.UTF_8);

        BackupSnapshot missingColumn = open(file, null);
        missingColumn.tables.get("task").get(0).remove("title");
        assertCorrupt(restore(missingColumn));

        BackupSnapshot wrongType = open(file, null);
        wrongType.tables.get("task").get(0).put("categoryId", "not a number");
        assertCorrupt(restore(wrongType));

        BackupSnapshot nullRequired = open(file, null);
        nullRequired.tables.get("habit").get(0).put("name", null);
        assertCorrupt(restore(nullRequired));

        BackupSnapshot textInNumber = open(file, null);
        textInNumber.tables.get("transactions").get(0).put("amountMinor", 1.5); // not a whole number
        assertCorrupt(restore(textInNumber));

        assertSampleData(); // still all there
    }

    private static void assertCorrupt(Result<Void> result) {
        assertFalse(result.isSuccess());
        assertTrue(result.getError() instanceof BackupException);
        assertEquals(BackupException.Reason.CORRUPT, ((BackupException) result.getError()).getReason());
    }

    @Test
    public void extraColumnsAndUnknownTables_areIgnored() throws Exception {
        fillSampleData();
        String file = new String(backupTo(null).toByteArray(), StandardCharsets.UTF_8);
        BackupSnapshot snapshot = open(file, null);
        snapshot.tables.get("task").get(0).put("columnFromTheFuture", "x");
        assertTrue(restore(snapshot).isSuccess());
        assertSampleData();
    }

    @Test
    public void aBackupWithoutCategories_getsTheDefaultsBack() throws Exception {
        fillSampleData();
        String file = new String(backupTo(null).toByteArray(), StandardCharsets.UTF_8);
        String emptyBackup = file.replaceAll("\"tables\":\\{.*\\}\\}$", "\"tables\":{}}");
        BackupSnapshot snapshot = open(emptyBackup, null);
        assertEquals(0, snapshot.summary().tasks);
        assertTrue(restore(snapshot).isSuccess());
        assertEquals(0, countRows("task"));
        assertEquals(0, countRows("user_profile"));
        assertFalse("default categories are seeded", container.database().taskCategoryDao().getAll().isEmpty());
        assertFalse(container.database().financeDao().getCategories().isEmpty());
    }

    @Test
    public void aBackupFromBeforeTasksPlus_restoresWithDefaults() throws Exception {
        fillSampleData();
        String file = new String(backupTo(null).toByteArray(), StandardCharsets.UTF_8);
        BackupSnapshot old = open(file, null);
        // what a version-4 backup looked like: no checklist table, none of the new task columns
        old.tables.remove("subtask");
        for (java.util.Map<String, Object> row : old.tables.get("habit")) row.remove("reminderTime"); // before habit reminders
        for (java.util.Map<String, Object> row : old.tables.get("habit_completion")) row.remove("note"); // and notes
        for (java.util.Map<String, Object> row : old.tables.get("task")) {
            for (String column : new String[]{"tags", "recurrenceType", "recurrenceInterval", "recurrenceAnchorDay", "recurrenceSeries"}) {
                row.remove(column);
            }
        }
        assertTrue(restore(old).isSuccess());
        com.nexora.app.feature.tasks.data.TaskEntity task = container.database().taskDao().getFutureReminders(0L).get(0);
        assertEquals("", task.tags);
        assertEquals(com.nexora.app.feature.tasks.domain.RecurrenceType.NONE, task.recurrenceType);
        assertEquals(1, task.recurrenceInterval);
        assertEquals("", task.recurrenceSeries);
        assertEquals(0, container.database().subtaskDao().getForTask(task.id).size());
        com.nexora.app.feature.habits.data.HabitEntity habit = container.database().habitDao().getAll().get(0);
        assertEquals(null, habit.reminderTime);
        assertEquals("", container.database().habitDao().getCompletion(habit.id, (int) container.clock().today().toEpochDay()).note);
    }

    @Test
    public void notABackup_isRefused() throws Exception {
        Result<BackupSnapshot> result = await(cb -> repository.open("just some text", null, cb));
        assertFalse(result.isSuccess());
        assertEquals(BackupException.Reason.NOT_A_BACKUP, ((BackupException) result.getError()).getReason());
    }

    @Test
    public void readText_refusesAFileThatIsMuchTooLarge() throws Exception {
        java.io.InputStream endless = new java.io.InputStream() {
            @Override public int read() { return 'a'; }
            @Override public int read(byte[] b, int off, int len) {
                java.util.Arrays.fill(b, off, off + len, (byte) 'a');
                return len;
            }
        };
        Result<String> result = await(cb -> repository.readText(endless, cb));
        assertFalse(result.isSuccess());
        assertEquals(BackupException.Reason.TOO_LARGE, ((BackupException) result.getError()).getReason());
    }

    @Test
    public void readText_returnsTheFileText() throws Exception {
        Result<String> result = await(cb -> repository.readText(
                new ByteArrayInputStream("héllo".getBytes(StandardCharsets.UTF_8)), cb));
        assertEquals("héllo", result.getValue());
    }

    @Test
    public void csvExports_listTheRows_andNeutraliseFormulas() throws Exception {
        fillSampleData();

        ByteArrayOutputStream transactions = new ByteArrayOutputStream();
        Result<Integer> t = await(cb -> repository.exportTransactionsCsv(transactions, cb));
        assertEquals(Integer.valueOf(1), t.getValue());
        String csv = new String(transactions.toByteArray(), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("﻿Date;Type;Category;Amount (MAD);Note\r\n"));
        assertTrue(csv.contains(";Expense;"));
        assertTrue(csv.contains(";123.45;"));
        assertTrue("a note starting with = is defused", csv.contains(";'=cmd|' /C calc'!A0\r\n"));

        ByteArrayOutputStream tasks = new ByteArrayOutputStream();
        Result<Integer> k = await(cb -> repository.exportTasksCsv(tasks, cb));
        assertEquals(Integer.valueOf(1), k.getValue());
        String taskCsv = new String(tasks.toByteArray(), StandardCharsets.UTF_8);
        assertTrue(taskCsv.startsWith("﻿Title;Description;"));
        assertTrue("title with ; and quotes is quoted", taskCsv.contains("\"Pay rent; \"\"before\"\" the 5th\""));
        assertTrue(taskCsv.contains("\"line one\nline two ☕\""));
        assertTrue(taskCsv.contains(";Pending;"));
    }

    @Test
    public void csvExports_withNoData_areJustHeaders() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Result<Integer> t = await(cb -> repository.exportTransactionsCsv(out, cb));
        assertEquals(Integer.valueOf(0), t.getValue());
        assertEquals("﻿Date;Type;Category;Amount (MAD);Note\r\n", new String(out.toByteArray(), StandardCharsets.UTF_8));
    }

    @Test
    public void aBackupOfNothing_restoresToNothing() throws Exception {
        ByteArrayOutputStream file = backupTo(null);
        fillSampleData();
        BackupSnapshot snapshot = open(new String(file.toByteArray(), StandardCharsets.UTF_8), null);
        assertTrue(restore(snapshot).isSuccess());
        assertEquals(0, countRows("task"));
        assertEquals(0, countRows("transactions"));
        assertNull(container.database().userProfileDao().get());
    }

    @Test
    public void theBackupFile_hasTheDocumentedShape() throws Exception {
        fillSampleData();
        String file = new String(backupTo(null).toByteArray(), StandardCharsets.UTF_8);
        assertTrue(file.startsWith("{\"format\":\"nexora-backup\",\"formatVersion\":1,\"dbVersion\":7,"));
        for (String table : BackupSnapshot.TABLES) {
            assertTrue("table " + table, file.contains("\"" + table + "\":["));
        }
        try {
            BackupSnapshot back = open(file, null);
            assertEquals(7, back.dbVersion);
        } catch (AssertionError e) {
            fail("the file just written could not be read: " + e.getMessage());
        }
    }
}
