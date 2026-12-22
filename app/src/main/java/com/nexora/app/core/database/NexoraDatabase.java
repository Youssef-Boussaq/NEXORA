package com.nexora.app.core.database;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.nexora.app.feature.finance.data.BudgetEntity;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.data.AccountEntity;
import com.nexora.app.feature.finance.data.AccountSeed;
import com.nexora.app.feature.finance.data.FinanceCategorySeed;
import com.nexora.app.feature.finance.data.FinancePlusDao;
import com.nexora.app.feature.finance.data.RecurringEntity;
import com.nexora.app.feature.finance.data.SavingsGoalEntity;
import com.nexora.app.feature.finance.data.TransferEntity;
import com.nexora.app.feature.finance.data.FinanceConverters;
import com.nexora.app.feature.finance.data.FinanceDao;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;
import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitConverters;
import com.nexora.app.feature.habits.data.HabitDao;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.settings.data.UserProfileDao;
import com.nexora.app.feature.settings.data.UserProfileEntity;
import com.nexora.app.feature.tasks.data.SubtaskDao;
import com.nexora.app.feature.tasks.data.SubtaskEntity;
import com.nexora.app.feature.tasks.data.TaskCategoryDao;
import com.nexora.app.feature.tasks.data.TaskCategoryEntity;
import com.nexora.app.feature.tasks.data.TaskCategorySeed;
import com.nexora.app.feature.tasks.data.TaskConverters;
import com.nexora.app.feature.tasks.data.TaskDao;
import com.nexora.app.feature.tasks.data.TaskEntity;

/**
 * The single NEXORA database. Feature entities are added here phase by phase.
 * Schema JSON is exported to app/schemas/ — once a version ships, every change needs a version bump
 * plus a Migration (never destructive fallback in release).
 *
 * <ul>
 *   <li>v1 — user_profile</li>
 *   <li>v2 — task_category, task (Phase 3)</li>
 *   <li>v3 — habit, habit_completion (Phase 4)</li>
 *   <li>v4 — finance_category, transactions, budget (Phase 5)</li>
 *   <li>v5 — subtask, and repeat/tag columns on task (Phase 12)</li>
 *   <li>v6 — habit reminder time, note on a habit check-in (Phase 13)</li>
 *   <li>v7 — account, transfer, savings_goal, recurring_transaction, account on transactions (Phase 14)</li>
 * </ul>
 */
@Database(
        entities = {
                UserProfileEntity.class,
                TaskCategoryEntity.class,
                TaskEntity.class,
                HabitEntity.class,
                HabitCompletionEntity.class,
                FinanceCategoryEntity.class,
                FinanceTransactionEntity.class,
                BudgetEntity.class,
                SubtaskEntity.class,
                AccountEntity.class,
                TransferEntity.class,
                SavingsGoalEntity.class,
                RecurringEntity.class
        },
        version = NexoraDatabase.VERSION,
        exportSchema = true
)
@TypeConverters({TaskConverters.class, HabitConverters.class, FinanceConverters.class})
public abstract class NexoraDatabase extends RoomDatabase {

    /** The schema version. Bump it here with a Migration; backups record it and refuse a newer one. */
    public static final int VERSION = 7;

    public static final String FILE_NAME = "nexora.db";

    public abstract UserProfileDao userProfileDao();

    public abstract TaskDao taskDao();

    public abstract TaskCategoryDao taskCategoryDao();

    public abstract SubtaskDao subtaskDao();

    public abstract FinancePlusDao financePlusDao();

    public abstract HabitDao habitDao();

    public abstract FinanceDao financeDao();

    /** Seeds default data when the database file is first created. Migrations seed their own data. */
    @NonNull
    public static RoomDatabase.Callback seedCallback() {
        return new RoomDatabase.Callback() {
            @Override
            public void onCreate(@NonNull SupportSQLiteDatabase db) {
                TaskCategorySeed.insertDefaults(db);
                FinanceCategorySeed.insertDefaults(db);
                AccountSeed.insertDefault(db);
            }
        };
    }

    /** Built once by {@link com.nexora.app.di.AppContainer}; do not call from elsewhere. */
    @NonNull
    public static NexoraDatabase create(@NonNull Context context) {
        return Room.databaseBuilder(context.getApplicationContext(), NexoraDatabase.class, FILE_NAME)
                .addMigrations(Migrations.ALL)
                .addCallback(seedCallback())
                .build();
    }
}
