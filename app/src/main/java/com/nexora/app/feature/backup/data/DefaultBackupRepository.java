package com.nexora.app.feature.backup.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationManagerCompat;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.database.NexoraDatabase;
import com.nexora.app.core.notification.ReminderScheduler;
import com.nexora.app.core.time.Clock;
import com.nexora.app.core.ui.ThemeStore;
import com.nexora.app.feature.backup.domain.BackupCodec;
import com.nexora.app.feature.backup.domain.BackupCrypto;
import com.nexora.app.feature.backup.domain.BackupException;
import com.nexora.app.feature.backup.domain.BackupSnapshot;
import com.nexora.app.feature.backup.domain.CsvExports;
import com.nexora.app.feature.finance.data.AccountSeed;
import com.nexora.app.feature.finance.data.FinanceCategorySeed;
import com.nexora.app.feature.settings.data.UserProfileEntity;
import com.nexora.app.feature.tasks.data.TaskCategorySeed;
import com.nexora.app.feature.tasks.data.TaskEntity;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

/**
 * Works on the database table by table (names and columns come from the schema, not from hand-written mapping),
 * so a new column is backed up and restored without changing this class.
 */
public final class DefaultBackupRepository implements BackupRepository {

    /** Largest backup file accepted: far more than a lifetime of personal data. */
    static final int MAX_FILE_BYTES = 50 * 1024 * 1024;

    private final Context context;
    private final NexoraDatabase database;
    private final ReminderScheduler reminders;
    private final AppExecutors executors;
    private final Clock clock;
    private final ThemeStore themeStore;
    private final BackupPrefs prefs;
    private final BackupCrypto crypto;

    public DefaultBackupRepository(@NonNull Context context, @NonNull NexoraDatabase database,
                                   @NonNull ReminderScheduler reminders, @NonNull AppExecutors executors,
                                   @NonNull Clock clock, @NonNull ThemeStore themeStore, @NonNull BackupPrefs prefs,
                                   @NonNull BackupCrypto crypto) {
        this.context = context.getApplicationContext();
        this.database = database;
        this.reminders = reminders;
        this.executors = executors;
        this.clock = clock;
        this.themeStore = themeStore;
        this.prefs = prefs;
        this.crypto = crypto;
    }

    @Override
    public long lastBackupAtMillis() {
        return prefs.lastBackupAtMillis();
    }

    // ---- creating a backup ------------------------------------------------------------------------------------

    @Override
    public void createBackup(@NonNull OutputStream out, @Nullable char[] password,
                             @NonNull ResultCallback<BackupSnapshot.Summary> callback) {
        run(() -> {
            try (OutputStream stream = out) {
                BackupSnapshot snapshot = new BackupSnapshot(NexoraDatabase.VERSION, appVersion(),
                        clock.nowMillis(), readAllTables());
                String text = BackupCodec.encode(snapshot);
                if (password != null && password.length > 0) {
                    text = crypto.encrypt(text, password);
                }
                stream.write(text.getBytes(StandardCharsets.UTF_8));
                stream.flush();
                prefs.setLastBackupAtMillis(snapshot.createdAtMillis);
                return snapshot.summary();
            } finally {
                if (password != null) Arrays.fill(password, '\0');
            }
        }, callback);
    }

    private Map<String, List<Map<String, Object>>> readAllTables() {
        // One transaction, so every table is read at the same moment.
        return database.runInTransaction((Callable<Map<String, List<Map<String, Object>>>>) () -> {
            SupportSQLiteDatabase db = database.getOpenHelper().getReadableDatabase();
            Map<String, List<Map<String, Object>>> tables = new LinkedHashMap<>();
            for (String table : BackupSnapshot.TABLES) {
                List<Map<String, Object>> rows = new ArrayList<>();
                try (Cursor cursor = db.query("SELECT * FROM " + table)) {
                    String[] names = cursor.getColumnNames();
                    while (cursor.moveToNext()) {
                        Map<String, Object> row = new LinkedHashMap<>();
                        for (int i = 0; i < names.length; i++) {
                            switch (cursor.getType(i)) {
                                case Cursor.FIELD_TYPE_INTEGER: row.put(names[i], cursor.getLong(i)); break;
                                case Cursor.FIELD_TYPE_FLOAT: row.put(names[i], cursor.getDouble(i)); break;
                                case Cursor.FIELD_TYPE_STRING: row.put(names[i], cursor.getString(i)); break;
                                default: row.put(names[i], null);
                            }
                        }
                        rows.add(row);
                    }
                }
                tables.put(table, rows);
            }
            return tables;
        });
    }

    private String appVersion() {
        try {
            String name = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
            return name == null ? "" : name;
        } catch (Exception e) {
            return "";
        }
    }

    // ---- reading a backup -------------------------------------------------------------------------------------

    @Override
    public void readText(@NonNull InputStream in, @NonNull ResultCallback<String> callback) {
        run(() -> {
            try (InputStream stream = in) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[16 * 1024];
                int read;
                while ((read = stream.read(buffer)) != -1) {
                    if (bytes.size() + read > MAX_FILE_BYTES) {
                        throw new BackupException(BackupException.Reason.TOO_LARGE, "The file is too large");
                    }
                    bytes.write(buffer, 0, read);
                }
                return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
            }
        }, callback);
    }

    @Override
    public void open(@NonNull String fileText, @Nullable char[] password,
                     @NonNull ResultCallback<BackupSnapshot> callback) {
        run(() -> {
            try {
                String text = BackupCrypto.isEncrypted(fileText) ? crypto.decrypt(fileText, password) : fileText;
                return BackupCodec.decode(text, NexoraDatabase.VERSION);
            } finally {
                if (password != null) Arrays.fill(password, '\0');
            }
        }, callback);
    }

    // ---- restoring --------------------------------------------------------------------------------------------

    private static final class Column {
        final String name;
        final String type;
        final boolean notNull;
        final boolean hasDefault;
        final boolean primaryKey;

        Column(String name, String type, boolean notNull, boolean hasDefault, boolean primaryKey) {
            this.name = name;
            this.type = type;
            this.notNull = notNull;
            this.hasDefault = hasDefault;
            this.primaryKey = primaryKey;
        }
    }

    @Override
    public void restore(@NonNull BackupSnapshot snapshot, @NonNull ResultCallback<Void> callback) {
        executors.diskIO().execute(() -> {
            Result<Void> result;
            String themeMode = null;
            boolean restored = false;
            try {
                SupportSQLiteDatabase db = database.getOpenHelper().getWritableDatabase();
                Map<String, List<ContentValues>> prepared = prepare(db, snapshot); // checks everything first
                List<TaskEntity> oldReminders = database.taskDao().getFutureReminders(0L);

                database.runInTransaction(() -> {
                    for (int i = BackupSnapshot.TABLES.size() - 1; i >= 0; i--) {
                        db.execSQL("DELETE FROM " + BackupSnapshot.TABLES.get(i));
                    }
                    for (String table : BackupSnapshot.TABLES) {
                        for (ContentValues values : prepared.get(table)) {
                            if (db.insert(table, SQLiteDatabase.CONFLICT_ABORT, values) == -1L) {
                                throw new BackupException(BackupException.Reason.CORRUPT,
                                        "A row of " + table + " could not be restored");
                            }
                        }
                    }
                    if (rowCount(db, "task_category") == 0) TaskCategorySeed.insertDefaults(db);
                    if (rowCount(db, "finance_category") == 0) FinanceCategorySeed.insertDefaults(db);
                    if (rowCount(db, "account") == 0) AccountSeed.insertDefault(db); // an older backup has no accounts
                    try (Cursor broken = db.query("PRAGMA foreign_key_check")) {
                        if (broken.moveToFirst()) {
                            throw new BackupException(BackupException.Reason.CORRUPT,
                                    "The backup points to data it does not contain");
                        }
                    }
                });
                restored = true;

                // The data is in. Now make the phone match it: old alarms go, new ones are set.
                for (TaskEntity task : oldReminders) {
                    reminders.cancel(task.id);
                }
                for (TaskEntity task : database.taskDao().getFutureReminders(clock.nowMillis())) {
                    if (task.reminderAt != null) reminders.schedule(task.id, task.reminderAt);
                }
                com.nexora.app.core.work.RescheduleRemindersWorker.enqueue(context); // habit reminders too
                UserProfileEntity profile = database.userProfileDao().get();
                themeMode = profile == null ? "SYSTEM" : profile.themeMode;
                result = Result.success(null);
            } catch (RuntimeException e) {
                result = Result.failure(e);
            }
            Result<Void> done = result;
            String theme = themeMode;
            boolean changed = restored;
            executors.mainThread().execute(() -> {
                if (changed) {
                    NotificationManagerCompat.from(context).cancelAll();
                    if (theme != null) themeStore.apply(theme);
                }
                callback.onResult(done);
            });
        });
    }

    private static long rowCount(SupportSQLiteDatabase db, String table) {
        try (Cursor cursor = db.query("SELECT COUNT(*) FROM " + table)) {
            return cursor.moveToFirst() ? cursor.getLong(0) : 0L;
        }
    }

    /** Matches every backup row with the real columns. Throws CORRUPT for anything that does not fit. */
    private Map<String, List<ContentValues>> prepare(SupportSQLiteDatabase db, BackupSnapshot snapshot) {
        Map<String, List<ContentValues>> prepared = new LinkedHashMap<>();
        for (String table : BackupSnapshot.TABLES) {
            List<Column> columns = columnsOf(db, table);
            List<ContentValues> rows = new ArrayList<>();
            List<Map<String, Object>> source = snapshot.tables.get(table);
            int index = 0;
            if (source != null) {
                for (Map<String, Object> row : source) {
                    rows.add(toValues(table, index++, columns, row));
                }
            }
            prepared.put(table, rows);
        }
        return prepared;
    }

    private List<Column> columnsOf(SupportSQLiteDatabase db, String table) {
        List<Column> columns = new ArrayList<>();
        try (Cursor cursor = db.query("PRAGMA table_info(" + table + ")")) {
            while (cursor.moveToNext()) {
                columns.add(new Column(cursor.getString(1), cursor.getString(2).toUpperCase(java.util.Locale.ROOT),
                        cursor.getInt(3) != 0, !cursor.isNull(4), cursor.getInt(5) != 0));
            }
        }
        return Collections.unmodifiableList(columns);
    }

    private ContentValues toValues(String table, int index, List<Column> columns, Map<String, Object> row) {
        ContentValues values = new ContentValues();
        for (Column column : columns) {
            Object value = row.get(column.name);
            if (value == null) {
                if (column.primaryKey || (column.notNull && !column.hasDefault)) {
                    throw corrupt(table, index, "is missing " + column.name);
                }
                if (!column.notNull) {
                    values.putNull(column.name);
                } // else: a column added after the backup was made keeps its default
            } else if (column.type.startsWith("INT")) {
                if (value instanceof Long) {
                    values.put(column.name, (Long) value);
                } else if (value instanceof Double && (Double) value == Math.rint((Double) value)) {
                    values.put(column.name, ((Double) value).longValue());
                } else {
                    throw corrupt(table, index, "has a bad value for " + column.name);
                }
            } else if (column.type.startsWith("TEXT")) {
                if (!(value instanceof String)) {
                    throw corrupt(table, index, "has a bad value for " + column.name);
                }
                values.put(column.name, (String) value);
            } else {
                throw corrupt(table, index, "has an unsupported column " + column.name);
            }
        }
        return values;
    }

    private static BackupException corrupt(String table, int index, String what) {
        return new BackupException(BackupException.Reason.CORRUPT, "Row " + (index + 1) + " of " + table + " " + what);
    }

    // ---- spreadsheet exports ----------------------------------------------------------------------------------

    @Override
    public void exportTransactionsCsv(@NonNull OutputStream out, @NonNull ResultCallback<Integer> callback) {
        run(() -> {
            SupportSQLiteDatabase db = database.getOpenHelper().getReadableDatabase();
            List<CsvExports.TransactionRow> rows = new ArrayList<>();
            try (Cursor c = db.query("SELECT t.date, t.type, c.name, t.amountMinor, t.note FROM transactions t "
                    + "LEFT JOIN finance_category c ON c.id = t.categoryId ORDER BY t.date DESC, t.id DESC")) {
                while (c.moveToNext()) {
                    rows.add(new CsvExports.TransactionRow(c.getInt(0), c.getString(1), c.getString(2),
                            c.getLong(3), c.getString(4)));
                }
            }
            write(out, CsvExports.transactions(rows));
            return rows.size();
        }, callback);
    }

    @Override
    public void exportTasksCsv(@NonNull OutputStream out, @NonNull ResultCallback<Integer> callback) {
        run(() -> {
            SupportSQLiteDatabase db = database.getOpenHelper().getReadableDatabase();
            List<CsvExports.TaskRow> rows = new ArrayList<>();
            try (Cursor c = db.query("SELECT t.title, t.description, c.name, t.priority, t.status, t.dueDate, "
                    + "t.startTime, t.reminderAt, t.completedAt FROM task t "
                    + "LEFT JOIN task_category c ON c.id = t.categoryId "
                    + "ORDER BY t.dueDate IS NULL, t.dueDate, t.startTime IS NULL, t.startTime, t.id")) {
                while (c.moveToNext()) {
                    rows.add(new CsvExports.TaskRow(c.getString(0), c.getString(1), c.getString(2), c.getString(3),
                            c.getString(4), c.isNull(5) ? null : c.getInt(5), c.isNull(6) ? null : c.getInt(6),
                            c.isNull(7) ? null : c.getLong(7), c.isNull(8) ? null : c.getLong(8)));
                }
            }
            write(out, CsvExports.tasks(rows, clock.zone()));
            return rows.size();
        }, callback);
    }

    private static void write(OutputStream out, String text) throws IOException {
        try (OutputStream stream = out) {
            stream.write(text.getBytes(StandardCharsets.UTF_8));
            stream.flush();
        }
    }

    private <T> void run(Callable<T> work, ResultCallback<T> callback) {
        executors.diskIO().execute(() -> {
            Result<T> result;
            try {
                result = Result.success(work.call());
            } catch (Exception e) {
                result = Result.failure(e);
            }
            Result<T> done = result;
            executors.mainThread().execute(() -> callback.onResult(done));
        });
    }
}
