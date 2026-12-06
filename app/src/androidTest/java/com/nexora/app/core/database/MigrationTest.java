package com.nexora.app.core.database;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.nexora.app.feature.settings.data.UserProfileEntity;
import com.nexora.app.feature.tasks.data.TaskCategoryEntity;
import com.nexora.app.feature.tasks.data.TaskEntity;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * Upgrades a real v1 database file (built from the exported schema) with the production migration.
 * Room validates the migrated schema against v2 when it opens the file, so a wrong or missing column,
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

    private NexoraDatabase openWithMigrations() {
        return Room.databaseBuilder(context, NexoraDatabase.class, TEST_DB)
                .addMigrations(Migrations.MIGRATION_1_2)
                .build();
    }

    @Test
    public void migrate1To2_keepsTheProfile_seedsCategories_andCreatesTaskTable() throws Exception {
        SQLiteDatabase v1 = SchemaDatabaseFactory.create(context, TEST_DB, 1);
        v1.execSQL("INSERT INTO user_profile (id, displayName, defaultCurrency, openingBalanceMinor, "
                + "themeMode, createdAt, updatedAt) VALUES (1, 'Youssef', 'MAD', 5000, 'SYSTEM', 1, 1)");
        v1.close();

        NexoraDatabase db = openWithMigrations();
        try {
            db.getOpenHelper().getWritableDatabase(); // runs the migration and validates the schema

            UserProfileEntity profile = db.userProfileDao().get();
            assertNotNull(profile);
            assertEquals("Youssef", profile.displayName);
            assertEquals(5000L, profile.openingBalanceMinor);

            List<String> names = new ArrayList<>();
            for (TaskCategoryEntity category : db.taskCategoryDao().getAll()) {
                names.add(category.name);
            }
            assertEquals(List.of("Personal", "Work", "Study", "Health", "Other"), names);

            // The migrated task table accepts a task linked to a seeded category.
            TaskEntity task = new TaskEntity();
            task.uuid = "migrated-uuid";
            task.title = "After migration";
            task.categoryId = db.taskCategoryDao().getAll().get(0).id;
            task.createdAt = 1L;
            task.updatedAt = 1L;
            long id = db.taskDao().insert(task);
            assertEquals("After migration", db.taskDao().getById(id).title);
        } finally {
            db.close();
        }
    }

    @Test
    public void migrate1To2_onAnEmptyV1Database_stillSucceeds() throws Exception {
        SchemaDatabaseFactory.create(context, TEST_DB, 1).close();
        NexoraDatabase db = openWithMigrations();
        try {
            db.getOpenHelper().getWritableDatabase();
            assertEquals(5, db.taskCategoryDao().getAll().size());
        } finally {
            db.close();
        }
    }
}
