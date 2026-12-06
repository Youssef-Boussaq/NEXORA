package com.nexora.app.core.database;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.NonNull;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;

/**
 * Creates a database file at an OLD schema version from the JSON Room exported to app/schemas/, exactly
 * the way a user's phone would hold it. Migration tests then open it with Room and the migration under test.
 *
 * <p>This replaces Room's MigrationTestHelper, whose Kotlin serialization dependency clashes with the
 * version the app's own runtime classpath resolves to (AGP consistent resolution).
 */
final class SchemaDatabaseFactory {

    private SchemaDatabaseFactory() {
    }

    /** Deletes any previous file, then creates {@code name} with the full schema of {@code version}. */
    @NonNull
    static SQLiteDatabase create(@NonNull Context targetContext, @NonNull String name, int version) throws Exception {
        File file = targetContext.getDatabasePath(name);
        targetContext.deleteDatabase(name);
        file.getParentFile().mkdirs();

        JSONObject schema = readSchema(version).getJSONObject("database");
        SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(file, null);
        JSONArray entities = schema.getJSONArray("entities");
        for (int i = 0; i < entities.length(); i++) {
            JSONObject entity = entities.getJSONObject(i);
            String table = entity.getString("tableName");
            db.execSQL(entity.getString("createSql").replace("${TABLE_NAME}", table));
            JSONArray indices = entity.optJSONArray("indices");
            for (int k = 0; indices != null && k < indices.length(); k++) {
                db.execSQL(indices.getJSONObject(k).getString("createSql").replace("${TABLE_NAME}", table));
            }
        }
        JSONArray setup = schema.getJSONArray("setupQueries"); // room_master_table + identity hash
        for (int i = 0; i < setup.length(); i++) {
            db.execSQL(setup.getString(i));
        }
        db.setVersion(version);
        return db;
    }

    private static JSONObject readSchema(int version) throws Exception {
        // androidTest assets include app/schemas (see app/build.gradle.kts).
        String path = NexoraDatabase.class.getName() + "/" + version + ".json";
        Context testContext = InstrumentationRegistry.getInstrumentation().getContext();
        try (InputStream in = testContext.getAssets().open(path)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) {
                out.write(buffer, 0, n);
            }
            return new JSONObject(out.toString("UTF-8"));
        }
    }
}
