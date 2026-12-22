package com.nexora.app.core.database;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.nexora.app.feature.finance.data.BudgetEntity;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;
import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.settings.data.UserProfileEntity;
import com.nexora.app.feature.tasks.data.TaskCategoryEntity;
import com.nexora.app.feature.tasks.data.TaskEntity;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * Upgrades real old-version database files (built from the exported schemas) with the production
 * migrations. Room validates the migrated schema when it opens the file, so a wrong or missing column,
 * index or foreign key makes {@code getWritableDatabase()} throw.
 */
@RunWith(AndroidJUnit4.class)
public class MigrationTest {

    private static final String TEST_DB = "migration-test.db";

    private final Context context = ApplicationProvider.getApplicationContext();

    @After
    public void deleteDatabase() {
        context.deleteDatabase(TEST_DB);
    }

    private NexoraDatabase open() {
        return Room.databaseBuilder(context, NexoraDatabase.class, TEST_DB)
                .addMigrations(Migrations.ALL)
                .build();
    }

    @Test
    public void migrate1ToLatest_keepsTheProfile_seedsTaskCategories_andCreatesEveryTable() throws Exception {
        SQLiteDatabase v1 = SchemaDatabaseFactory.create(context, TEST_DB, 1);
        v1.execSQL("INSERT INTO user_profile (id, displayName, defaultCurrency, openingBalanceMinor, "
                + "themeMode, createdAt, updatedAt) VALUES (1, 'Youssef', 'MAD', 5000, 'SYSTEM', 1, 1)");
        v1.close();

        NexoraDatabase db = open();
        try {
            db.getOpenHelper().getWritableDatabase(); // runs every migration and validates the schema

            UserProfileEntity profile = db.userProfileDao().get();
            assertNotNull(profile);
            assertEquals("Youssef", profile.displayName);
            assertEquals(5000L, profile.openingBalanceMinor);

            List<String> names = new ArrayList<>();
            for (TaskCategoryEntity category : db.taskCategoryDao().getAll()) {
                names.add(category.name);
            }
            assertEquals(List.of("Personal", "Work", "Study", "Health", "Other"), names);

            TaskEntity task = new TaskEntity();
            task.uuid = "migrated-uuid";
            task.title = "After migration";
            task.categoryId = db.taskCategoryDao().getAll().get(0).id;
            task.createdAt = 1L;
            task.updatedAt = 1L;
            long id = db.taskDao().insert(task);
            assertEquals("After migration", db.taskDao().getById(id).title);

            assertHabitTablesWork(db);
            assertFinanceTablesWork(db);
        } finally {
            db.close();
        }
    }

    @Test
    public void migrate1To2_onAnEmptyV1Database_stillSucceeds() throws Exception {
        SchemaDatabaseFactory.create(context, TEST_DB, 1).close();
        NexoraDatabase db = open();
        try {
            db.getOpenHelper().getWritableDatabase();
            assertEquals(5, db.taskCategoryDao().getAll().size());
        } finally {
            db.close();
        }
    }

    @Test
    public void migrate2To3_keepsExistingTasks_andAddsTheHabitTables() throws Exception {
        SQLiteDatabase v2 = SchemaDatabaseFactory.create(context, TEST_DB, 2);
        v2.execSQL("INSERT INTO task_category (id, name, iconKey, colorKey, isDefault, sortOrder) "
                + "VALUES (1, 'Personal', 'person', 'indigo', 1, 0)");
        v2.execSQL("INSERT INTO task (id, uuid, title, description, priority, status, categoryId, dueDate, "
                + "startTime, reminderAt, completedAt, createdAt, updatedAt) "
                + "VALUES (1, 'u1', 'Existing task', '', 'HIGH', 'PENDING', 1, 20000, NULL, NULL, NULL, 1, 1)");
        v2.close();

        NexoraDatabase db = open();
        try {
            db.getOpenHelper().getWritableDatabase();
            TaskEntity task = db.taskDao().getById(1);
            assertNotNull(task);
            assertEquals("Existing task", task.title);
            assertEquals(1, db.taskCategoryDao().getAll().size()); // v2 -> v3 must not reseed or duplicate
            assertHabitTablesWork(db);
        } finally {
            db.close();
        }
    }

    @Test
    public void migrate3To4_keepsHabitData_seedsFinanceCategories_andAddsTheFinanceTables() throws Exception {
        SQLiteDatabase v3 = SchemaDatabaseFactory.create(context, TEST_DB, 3);
        v3.execSQL("INSERT INTO user_profile (id, displayName, defaultCurrency, openingBalanceMinor, "
                + "themeMode, createdAt, updatedAt) VALUES (1, 'Youssef', 'MAD', 7500, 'SYSTEM', 1, 1)");
        v3.execSQL("INSERT INTO habit (id, uuid, name, description, category, frequencyType, daysOfWeekMask, "
                + "intervalDays, targetCount, targetUnit, startDate, isArchived, archivedAt, createdAt, updatedAt) "
                + "VALUES (1, 'h1', 'Existing habit', '', 'HEALTH', 'DAILY', 0, 0, 1, '', 20000, 0, NULL, 1, 1)");
        v3.close();

        NexoraDatabase db = open();
        try {
            db.getOpenHelper().getWritableDatabase();
            assertEquals("Existing habit", db.habitDao().getById(1).name);
            assertEquals(7500L, db.userProfileDao().get().openingBalanceMinor);

            List<String> names = new ArrayList<>();
            for (FinanceCategoryEntity category : db.financeDao().getCategories()) {
                names.add(category.type.name().charAt(0) + ":" + category.name);
            }
            assertEquals(13, names.size());
            assertEquals(1, java.util.Collections.frequency(names, "E:Food"));
            assertEquals(1, java.util.Collections.frequency(names, "I:Salary"));
            assertEquals(1, java.util.Collections.frequency(names, "E:Other"));
            assertEquals(1, java.util.Collections.frequency(names, "I:Other"));
            assertFinanceTablesWork(db);
        } finally {
            db.close();
        }
    }

    @Test
    public void migrate4To5_keepsTasks_withDefaults_andAddsTheChecklistTable() throws Exception {
        SQLiteDatabase v4 = SchemaDatabaseFactory.create(context, TEST_DB, 4);
        v4.execSQL("INSERT INTO task_category (id, name, iconKey, colorKey, isDefault, sortOrder) "
                + "VALUES (1, 'Personal', 'person', 'indigo', 1, 0)");
        v4.execSQL("INSERT INTO task (id, uuid, title, description, priority, status, categoryId, dueDate, "
                + "startTime, reminderAt, completedAt, createdAt, updatedAt) "
                + "VALUES (1, 't1', 'Old task', '', 'HIGH', 'PENDING', 1, 20000, NULL, NULL, NULL, 1, 1)");
        v4.close();

        NexoraDatabase db = open();
        try {
            db.getOpenHelper().getWritableDatabase();
            com.nexora.app.feature.tasks.data.TaskEntity task = db.taskDao().getById(1);
            assertEquals("Old task", task.title);
            assertEquals("", task.tags);
            assertEquals(com.nexora.app.feature.tasks.domain.RecurrenceType.NONE, task.recurrenceType);
            assertEquals(1, task.recurrenceInterval);
            assertEquals(0, task.recurrenceAnchorDay);
            assertEquals("", task.recurrenceSeries);

            com.nexora.app.feature.tasks.data.SubtaskEntity item = new com.nexora.app.feature.tasks.data.SubtaskEntity();
            item.taskId = 1;
            item.title = "First step";
            db.subtaskDao().insert(item);
            assertEquals(1, db.subtaskDao().getForTask(1).size());
            try {
                com.nexora.app.feature.tasks.data.SubtaskEntity orphan = new com.nexora.app.feature.tasks.data.SubtaskEntity();
                orphan.taskId = 999;
                orphan.title = "No parent";
                db.subtaskDao().insert(orphan);
                throw new AssertionError("expected a foreign key violation");
            } catch (SQLiteConstraintException expected) {
                // the foreign key from the migrated table is enforced
            }
            db.taskDao().deleteById(1);
            assertEquals(0, db.subtaskDao().getForTask(1).size()); // deleting a task deletes its checklist
        } finally {
            db.close();
        }
    }

    @Test
    public void migrate5To6_keepsHabits_withNoReminder_andAddsTheCheckInNote() throws Exception {
        SQLiteDatabase v5 = SchemaDatabaseFactory.create(context, TEST_DB, 5);
        v5.execSQL("INSERT INTO habit (id, uuid, name, description, category, frequencyType, daysOfWeekMask, "
                + "intervalDays, targetCount, targetUnit, startDate, isArchived, archivedAt, createdAt, updatedAt) "
                + "VALUES (1, 'h1', 'Old habit', '', 'HEALTH', 'DAILY', 0, 1, 1, '', 20000, 0, NULL, 1, 1)");
        v5.execSQL("INSERT INTO habit_completion (id, habitId, date, count, completedAt) VALUES (1, 1, 20001, 1, 5)");
        v5.close();

        NexoraDatabase db = open();
        try {
            db.getOpenHelper().getWritableDatabase();
            assertEquals("Old habit", db.habitDao().getById(1).name);
            assertEquals(null, db.habitDao().getById(1).reminderTime); // existing habits have no reminder
            assertEquals("", db.habitDao().getCompletion(1, 20001).note);

            HabitEntity habit = db.habitDao().getById(1);
            habit.reminderTime = 450;
            db.habitDao().update(habit);
            assertEquals(Integer.valueOf(450), db.habitDao().getById(1).reminderTime);
            assertEquals(1, db.habitDao().updateNote(1, 20001, "felt good"));
            assertEquals("felt good", db.habitDao().getCompletion(1, 20001).note);
            assertEquals(0, db.habitDao().updateNote(1, 29999, "no record that day"));
        } finally {
            db.close();
        }
    }

    @Test
    public void migrate6To7_putsEverythingInTheMainAccount_andAddsTheFinancePlusTables() throws Exception {
        SQLiteDatabase v6 = SchemaDatabaseFactory.create(context, TEST_DB, 6);
        v6.execSQL("INSERT INTO user_profile (id, displayName, defaultCurrency, openingBalanceMinor, "
                + "themeMode, createdAt, updatedAt) VALUES (1, 'Youssef', 'MAD', 9000, 'SYSTEM', 1, 1)");
        v6.execSQL("INSERT INTO finance_category (id, name, type, iconKey, colorKey, isDefault) "
                + "VALUES (1, 'Food', 'EXPENSE', 'food', 'default', 1)");
        v6.execSQL("INSERT INTO transactions (id, uuid, type, amountMinor, currency, categoryId, date, note, "
                + "createdAt, updatedAt) VALUES (1, 'old-tx', 'EXPENSE', 1500, 'MAD', 1, 20000, 'lunch', 1, 1)");
        v6.close();

        NexoraDatabase db = open();
        try {
            db.getOpenHelper().getWritableDatabase();
            assertEquals(1, db.financePlusDao().getAccounts().size());
            com.nexora.app.feature.finance.data.AccountEntity main = db.financePlusDao().getAccounts().get(0);
            assertEquals(1L, main.id);
            assertTrue(main.isDefault);
            assertEquals(1L, db.financeDao().getTransaction(1).accountId); // old transactions belong to it
            assertEquals(9000L, db.userProfileDao().get().openingBalanceMinor); // still in the profile

            com.nexora.app.feature.finance.data.AccountEntity bank = new com.nexora.app.feature.finance.data.AccountEntity();
            bank.name = "Bank";
            bank.type = com.nexora.app.feature.finance.domain.AccountType.BANK;
            bank.id = db.financePlusDao().insertAccount(bank);
            com.nexora.app.feature.finance.data.TransferEntity move = new com.nexora.app.feature.finance.data.TransferEntity();
            move.fromAccountId = 1;
            move.toAccountId = bank.id;
            move.amountMinor = 100;
            db.financePlusDao().insertTransfer(move);
            com.nexora.app.feature.finance.data.SavingsGoalEntity goal = new com.nexora.app.feature.finance.data.SavingsGoalEntity();
            goal.name = "Trip";
            goal.targetMinor = 5000;
            db.financePlusDao().insertGoal(goal);
            com.nexora.app.feature.finance.data.RecurringEntity rent = new com.nexora.app.feature.finance.data.RecurringEntity();
            rent.amountMinor = 3000;
            rent.categoryId = 1;
            rent.nextDate = 20100;
            db.financePlusDao().insertRecurring(rent);
            assertEquals(2, db.financePlusDao().getAccounts().size());
            assertEquals(1, db.financePlusDao().getActiveRecurring().size());
            assertEquals(0, db.financePlusDao().deleteAccount(1)); // the main account cannot be deleted
        } finally {
            db.close();
        }
    }

    /** Finance tables accept data, enforce the category foreign key, and keep one budget per category and month. */
    private static void assertFinanceTablesWork(NexoraDatabase db) {
        FinanceCategoryEntity category = db.financeDao().getCategories().get(0);
        FinanceTransactionEntity t = new FinanceTransactionEntity();
        t.uuid = "tx-uuid-" + System.nanoTime();
        t.type = category.type;
        t.amountMinor = 1_234;
        t.categoryId = category.id;
        t.date = 20_000;
        t.createdAt = 1L;
        t.updatedAt = 1L;
        long id = db.financeDao().insertTransaction(t);
        assertEquals(1_234, db.financeDao().getTransaction(id).amountMinor);

        BudgetEntity budget = new BudgetEntity();
        budget.month = 202603;
        budget.categoryId = category.id;
        budget.limitMinor = 5_000;
        db.financeDao().insertBudget(budget);
        try {
            db.financeDao().insertBudget(budget);
            throw new AssertionError("expected a unique constraint violation");
        } catch (SQLiteConstraintException expected) {
            // the unique index from the migrated table is enforced
        }
        try {
            t.uuid = "other-" + System.nanoTime();
            t.categoryId = 424_242L;
            db.financeDao().insertTransaction(t);
            throw new AssertionError("expected a foreign key violation");
        } catch (SQLiteConstraintException expected) {
            // the foreign key from the migrated table is enforced
        }
    }

    /** The new tables accept data, enforce one record per habit and day, and cascade on delete. */
    private static void assertHabitTablesWork(NexoraDatabase db) {
        HabitEntity habit = new HabitEntity();
        habit.uuid = "habit-uuid-" + System.nanoTime();
        habit.name = "Migrated habit";
        habit.startDate = 20_000;
        habit.createdAt = 1L;
        habit.updatedAt = 1L;
        long habitId = db.habitDao().insert(habit);

        HabitCompletionEntity completion = new HabitCompletionEntity();
        completion.habitId = habitId;
        completion.date = 20_001;
        completion.count = 1;
        completion.completedAt = 1L;
        db.habitDao().upsertCompletion(completion);
        db.habitDao().upsertCompletion(completion); // same day again: still one record
        assertEquals(1, db.habitDao().countCompletions(habitId));

        db.habitDao().deleteById(habitId);
        assertEquals(0, db.habitDao().countCompletions(habitId));

        try {
            completion.habitId = 424_242L;
            db.habitDao().upsertCompletion(completion);
            throw new AssertionError("expected a foreign key violation");
        } catch (SQLiteConstraintException expected) {
            // the foreign key from the migrated table is enforced
        }
    }
}
