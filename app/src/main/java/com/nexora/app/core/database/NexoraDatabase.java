package com.nexora.app.core.database;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.nexora.app.feature.settings.data.UserProfileDao;
import com.nexora.app.feature.settings.data.UserProfileEntity;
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
 * </ul>
 */
@Database(
        entities = {
                UserProfileEntity.class,
                TaskCategoryEntity.class,
                TaskEntity.class
        },
        version = 2,
        exportSchema = true
)
@TypeConverters(TaskConverters.class)
public abstract class NexoraDatabase extends RoomDatabase {

    public static final String FILE_NAME = "nexora.db";

    public abstract UserProfileDao userProfileDao();

    public abstract TaskDao taskDao();

    public abstract TaskCategoryDao taskCategoryDao();

    /** Seeds default data when the database file is first created. Migrations seed their own data. */
    @NonNull
    public static RoomDatabase.Callback seedCallback() {
        return new RoomDatabase.Callback() {
            @Override
            public void onCreate(@NonNull SupportSQLiteDatabase db) {
                TaskCategorySeed.insertDefaults(db);
            }
        };
    }

    /** Built once by {@link com.nexora.app.di.AppContainer}; do not call from elsewhere. */
    @NonNull
    public static NexoraDatabase create(@NonNull Context context) {
        return Room.databaseBuilder(context.getApplicationContext(), NexoraDatabase.class, FILE_NAME)
                .addMigrations(Migrations.MIGRATION_1_2)
                .addCallback(seedCallback())
                .build();
    }
}
