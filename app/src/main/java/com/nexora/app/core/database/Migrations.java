package com.nexora.app.core.database;

import androidx.annotation.NonNull;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.nexora.app.feature.finance.data.FinanceCategorySeed;
import com.nexora.app.feature.tasks.data.TaskCategorySeed;

/**
 * Schema migrations. Every released schema change needs an entry here plus a migration test.
 * The SQL must match the statements Room exports to app/schemas/ (copied from 2.json).
 */
public final class Migrations {

    private Migrations() {
    }

    /** v1 → v2: adds the task tables (Phase 3) and seeds the default task categories. */
    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `task_category` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`name` TEXT NOT NULL, "
                    + "`iconKey` TEXT NOT NULL, "
                    + "`colorKey` TEXT NOT NULL, "
                    + "`isDefault` INTEGER NOT NULL, "
                    + "`sortOrder` INTEGER NOT NULL)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_task_category_name` "
                    + "ON `task_category` (`name`)");

            db.execSQL("CREATE TABLE IF NOT EXISTS `task` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`uuid` TEXT NOT NULL, "
                    + "`title` TEXT NOT NULL, "
                    + "`description` TEXT NOT NULL, "
                    + "`priority` TEXT NOT NULL, "
                    + "`status` TEXT NOT NULL, "
                    + "`categoryId` INTEGER NOT NULL, "
                    + "`dueDate` INTEGER, "
                    + "`startTime` INTEGER, "
                    + "`reminderAt` INTEGER, "
                    + "`completedAt` INTEGER, "
                    + "`createdAt` INTEGER NOT NULL, "
                    + "`updatedAt` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`categoryId`) REFERENCES `task_category`(`id`) "
                    + "ON UPDATE NO ACTION ON DELETE RESTRICT )");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_dueDate` ON `task` (`dueDate`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_status_dueDate` ON `task` (`status`, `dueDate`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_categoryId` ON `task` (`categoryId`)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_task_uuid` ON `task` (`uuid`)");

            TaskCategorySeed.insertDefaults(db);
        }
    };

    /** v2 → v3: adds the habit tables (Phase 4). No seed data: habits are created by the user. */
    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `habit` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`uuid` TEXT NOT NULL, "
                    + "`name` TEXT NOT NULL, "
                    + "`description` TEXT NOT NULL, "
                    + "`category` TEXT NOT NULL, "
                    + "`frequencyType` TEXT NOT NULL, "
                    + "`daysOfWeekMask` INTEGER NOT NULL, "
                    + "`intervalDays` INTEGER NOT NULL, "
                    + "`targetCount` INTEGER NOT NULL, "
                    + "`targetUnit` TEXT NOT NULL, "
                    + "`startDate` INTEGER NOT NULL, "
                    + "`isArchived` INTEGER NOT NULL, "
                    + "`archivedAt` INTEGER, "
                    + "`createdAt` INTEGER NOT NULL, "
                    + "`updatedAt` INTEGER NOT NULL)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_habit_isArchived` ON `habit` (`isArchived`)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_habit_uuid` ON `habit` (`uuid`)");

            db.execSQL("CREATE TABLE IF NOT EXISTS `habit_completion` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`habitId` INTEGER NOT NULL, "
                    + "`date` INTEGER NOT NULL, "
                    + "`count` INTEGER NOT NULL, "
                    + "`completedAt` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`habitId`) REFERENCES `habit`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_habit_completion_habitId_date` "
                    + "ON `habit_completion` (`habitId`, `date`)");
        }
    };

    /** v3 → v4: adds the finance tables (Phase 5) and seeds the default income and expense categories. */
    public static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `finance_category` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`name` TEXT NOT NULL, "
                    + "`type` TEXT NOT NULL, "
                    + "`iconKey` TEXT NOT NULL, "
                    + "`colorKey` TEXT NOT NULL, "
                    + "`isDefault` INTEGER NOT NULL)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_finance_category_type_name` "
                    + "ON `finance_category` (`type`, `name`)");

            db.execSQL("CREATE TABLE IF NOT EXISTS `transactions` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`uuid` TEXT NOT NULL, "
                    + "`type` TEXT NOT NULL, "
                    + "`amountMinor` INTEGER NOT NULL, "
                    + "`currency` TEXT NOT NULL, "
                    + "`categoryId` INTEGER NOT NULL, "
                    + "`date` INTEGER NOT NULL, "
                    + "`note` TEXT NOT NULL, "
                    + "`createdAt` INTEGER NOT NULL, "
                    + "`updatedAt` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`categoryId`) REFERENCES `finance_category`(`id`) "
                    + "ON UPDATE NO ACTION ON DELETE RESTRICT )");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_date` ON `transactions` (`date`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_type_date` "
                    + "ON `transactions` (`type`, `date`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId_date` "
                    + "ON `transactions` (`categoryId`, `date`)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_transactions_uuid` "
                    + "ON `transactions` (`uuid`)");

            db.execSQL("CREATE TABLE IF NOT EXISTS `budget` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`month` INTEGER NOT NULL, "
                    + "`categoryId` INTEGER NOT NULL, "
                    + "`limitMinor` INTEGER NOT NULL, "
                    + "`lastAlertLevel` INTEGER NOT NULL)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_budget_month_categoryId` "
                    + "ON `budget` (`month`, `categoryId`)");

            FinanceCategorySeed.insertDefaults(db);
        }
    };
    /** v4 → v5 (Phase 12): repeat and tag columns on task, and the checklist table. */
    public static final Migration MIGRATION_4_5 = new Migration(4, 5) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE `task` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE `task` ADD COLUMN `recurrenceType` TEXT NOT NULL DEFAULT 'NONE'");
            db.execSQL("ALTER TABLE `task` ADD COLUMN `recurrenceInterval` INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE `task` ADD COLUMN `recurrenceAnchorDay` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE `task` ADD COLUMN `recurrenceSeries` TEXT NOT NULL DEFAULT ''");
            db.execSQL("CREATE TABLE IF NOT EXISTS `subtask` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`taskId` INTEGER NOT NULL, "
                    + "`title` TEXT NOT NULL, "
                    + "`isDone` INTEGER NOT NULL, "
                    + "`sortOrder` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`taskId`) REFERENCES `task`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_subtask_taskId` ON `subtask` (`taskId`)");
        }
    };

    /** v5 → v6 (Phase 13): a reminder time on habits and a note on check-ins. */
    public static final Migration MIGRATION_5_6 = new Migration(5, 6) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE `habit` ADD COLUMN `reminderTime` INTEGER");
            db.execSQL("ALTER TABLE `habit_completion` ADD COLUMN `note` TEXT NOT NULL DEFAULT ''");
        }
    };

    /** Every migration, in order. Declared last so it can reference the constants above. Used by the app and the migration tests. */
    public static final Migration[] ALL = {MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6};
}
