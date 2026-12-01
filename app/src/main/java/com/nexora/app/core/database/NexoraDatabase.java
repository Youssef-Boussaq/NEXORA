package com.nexora.app.core.database;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.nexora.app.feature.settings.data.UserProfileDao;
import com.nexora.app.feature.settings.data.UserProfileEntity;

/**
 * The single NEXORA database. Feature entities are added here phase by phase.
 * Schema JSON is exported to app/schemas/ — once a version ships, every change needs a version bump
 * plus a Migration (never destructive fallback in release).
 */
@Database(
        entities = {
                UserProfileEntity.class
        },
        version = 1,
        exportSchema = true
)
public abstract class NexoraDatabase extends RoomDatabase {

    public static final String FILE_NAME = "nexora.db";

    public abstract UserProfileDao userProfileDao();

    /** Built once by {@link com.nexora.app.di.AppContainer}; do not call from elsewhere. */
    @NonNull
    public static NexoraDatabase create(@NonNull Context context) {
        return Room.databaseBuilder(context.getApplicationContext(), NexoraDatabase.class, FILE_NAME)
                .build();
    }
}
