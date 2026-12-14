package com.nexora.app.feature.backup.domain;

import androidx.annotation.NonNull;

import com.nexora.app.core.json.Json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns a {@link BackupSnapshot} into the backup file text and back. The file is JSON:
 * <pre>{"format":"nexora-backup","formatVersion":1,"dbVersion":4,"appVersion":"1.0","createdAt":...,"tables":{...}}</pre>
 * Reading is forgiving about what an older or slightly different file lacks (a missing table is empty, an unknown
 * table or column is ignored) and strict about what could damage the data (wrong format, newer version, bad values).
 */
public final class BackupCodec {

    public static final String FORMAT = "nexora-backup";
    public static final int FORMAT_VERSION = 1;

    private BackupCodec() {
    }

    @NonNull
    public static String encode(@NonNull BackupSnapshot snapshot) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("format", FORMAT);
        root.put("formatVersion", (long) FORMAT_VERSION);
        root.put("dbVersion", (long) snapshot.dbVersion);
        root.put("appVersion", snapshot.appVersion);
        root.put("createdAt", snapshot.createdAtMillis);
        Map<String, Object> tables = new LinkedHashMap<>();
        for (String table : BackupSnapshot.TABLES) {
            List<Map<String, Object>> rows = snapshot.tables.get(table);
            tables.put(table, rows == null ? new ArrayList<>() : rows);
        }
        root.put("tables", tables);
        return Json.write(root);
    }

    /**
     * @param currentDbVersion the database version of this app; a backup from a newer one is refused
     * @throws BackupException when the text is not a usable backup
     */
    @NonNull
    public static BackupSnapshot decode(@NonNull String fileText, int currentDbVersion) {
        String text = ByteOrderMark.strip(fileText);
        Object parsed;
        try {
            parsed = Json.parse(text);
        } catch (Json.JsonException e) {
            throw new BackupException(BackupException.Reason.NOT_A_BACKUP, "This is not a NEXORA backup");
        }
        if (!(parsed instanceof Map)) {
            throw new BackupException(BackupException.Reason.NOT_A_BACKUP, "This is not a NEXORA backup");
        }
        Map<?, ?> root = (Map<?, ?>) parsed;
        if (!FORMAT.equals(root.get("format"))) {
            throw new BackupException(BackupException.Reason.NOT_A_BACKUP, "This is not a NEXORA backup");
        }
        long formatVersion = number(root.get("formatVersion"), "formatVersion");
        long dbVersion = number(root.get("dbVersion"), "dbVersion");
        if (formatVersion > FORMAT_VERSION || dbVersion > currentDbVersion) {
            throw new BackupException(BackupException.Reason.NEWER_VERSION,
                    "This backup was made by a newer version of NEXORA");
        }
        if (formatVersion < 1 || dbVersion < 1) {
            throw corrupt("Bad version numbers");
        }
        Object tablesValue = root.get("tables");
        if (!(tablesValue instanceof Map)) {
            throw corrupt("The backup has no tables");
        }
        Map<?, ?> rawTables = (Map<?, ?>) tablesValue;
        Map<String, List<Map<String, Object>>> tables = new LinkedHashMap<>();
        for (String table : BackupSnapshot.TABLES) {
            Object rowsValue = rawTables.get(table);
            List<Map<String, Object>> rows = new ArrayList<>();
            if (rowsValue != null) {
                if (!(rowsValue instanceof List)) {
                    throw corrupt("Table " + table + " is not a list");
                }
                int index = 0;
                for (Object rowValue : (List<?>) rowsValue) {
                    rows.add(readRow(table, index++, rowValue));
                }
            }
            tables.put(table, rows);
        }
        Object created = root.get("createdAt");
        Object app = root.get("appVersion");
        return new BackupSnapshot((int) dbVersion, app instanceof String ? (String) app : "",
                created instanceof Long ? (Long) created : 0L, tables);
    }

    private static Map<String, Object> readRow(String table, int index, Object rowValue) {
        if (!(rowValue instanceof Map)) {
            throw corrupt("Row " + index + " of " + table + " is not an object");
        }
        Map<String, Object> row = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) rowValue).entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Boolean) {
                value = ((Boolean) value) ? 1L : 0L;
            }
            if (value != null && !(value instanceof Long) && !(value instanceof Double) && !(value instanceof String)) {
                throw corrupt("Row " + index + " of " + table + " has a value that is not a number or text");
            }
            row.put((String) entry.getKey(), value);
        }
        return row;
    }

    private static long number(Object value, String name) {
        if (value instanceof Long) {
            return (Long) value;
        }
        throw corrupt("Missing or bad " + name);
    }

    private static BackupException corrupt(String message) {
        return new BackupException(BackupException.Reason.CORRUPT, message);
    }
}
