package com.nexora.app.core.database;

import androidx.annotation.NonNull;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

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
}
