package com.nexora.app.feature.tasks.data;

import androidx.annotation.NonNull;
import androidx.sqlite.db.SupportSQLiteDatabase;

/** The five default task categories. Used by the create callback and by the 1 → 2 migration. */
public final class TaskCategorySeed {

    // name, iconKey, colorKey
    private static final String[][] DEFAULTS = {
            {"Personal", "person", "indigo"},
            {"Work", "work", "blue"},
            {"Study", "school", "teal"},
            {"Health", "favorite", "red"},
            {"Other", "label", "slate"},
    };

    private TaskCategorySeed() {
    }

    public static void insertDefaults(@NonNull SupportSQLiteDatabase db) {
        for (int i = 0; i < DEFAULTS.length; i++) {
            db.execSQL(
                    "INSERT OR IGNORE INTO task_category (name, iconKey, colorKey, isDefault, sortOrder) "
                            + "VALUES (?, ?, ?, 1, ?)",
                    new Object[]{DEFAULTS[i][0], DEFAULTS[i][1], DEFAULTS[i][2], i});
        }
    }
}
