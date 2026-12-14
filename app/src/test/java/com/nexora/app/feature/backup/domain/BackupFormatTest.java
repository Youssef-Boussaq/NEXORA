package com.nexora.app.feature.backup.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The backup file format: writing it, reading it back, and refusing files that do not fit. */
public class BackupFormatTest {

    private static Map<String, Object> row(Object... keyValues) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) row.put((String) keyValues[i], keyValues[i + 1]);
        return row;
    }

    private static BackupSnapshot sample() {
        Map<String, List<Map<String, Object>>> tables = new LinkedHashMap<>();
        tables.put("task", new ArrayList<>(java.util.Arrays.asList(
                row("id", 1L, "title", "Pay rent \"March\"\nsecond line", "dueDate", 20528L, "reminderAt", null),
                row("id", 2L, "title", "Écrire", "dueDate", null, "reminderAt", 1_800_000_000_000L))));
        tables.put("transactions", new ArrayList<>(Collections.singletonList(
                row("id", 1L, "amountMinor", 12345L, "note", "café ☕"))));
        return new BackupSnapshot(4, "1.0", 1_790_000_000_000L, tables);
    }

    private static void assertReason(BackupException.Reason reason, String text) {
        try {
            BackupCodec.decode(text, 4);
            fail("should be refused: " + text);
        } catch (BackupException e) {
            assertEquals(text, reason, e.getReason());
        }
    }

    @Test
    public void roundTrip_keepsEveryRowAndValue() {
        BackupSnapshot back = BackupCodec.decode(BackupCodec.encode(sample()), 4);
        assertEquals(4, back.dbVersion);
        assertEquals("1.0", back.appVersion);
        assertEquals(1_790_000_000_000L, back.createdAtMillis);
        assertEquals(sample().tables.get("task"), back.tables.get("task"));
        assertEquals(sample().tables.get("transactions"), back.tables.get("transactions"));
    }

    @Test
    public void encode_alwaysWritesEveryTable_soTheFileShowsWhatIsEmpty() {
        BackupSnapshot back = BackupCodec.decode(BackupCodec.encode(sample()), 4);
        assertEquals(BackupSnapshot.TABLES, new ArrayList<>(back.tables.keySet()));
        assertEquals(0, back.count("habit"));
        assertEquals(2, back.count("task"));
    }

    @Test
    public void summary_countsTheMainTables() {
        BackupSnapshot.Summary summary = sample().summary();
        assertEquals(2, summary.tasks);
        assertEquals(0, summary.habits);
        assertEquals(1, summary.transactions);
        assertEquals(0, summary.budgets);
        assertEquals(1_790_000_000_000L, summary.createdAtMillis);
    }

    @Test
    public void tables_areListedParentsFirst() {
        List<String> order = BackupSnapshot.TABLES;
        assertTrue(order.indexOf("task_category") < order.indexOf("task"));
        assertTrue(order.indexOf("finance_category") < order.indexOf("transactions"));
        assertTrue(order.indexOf("habit") < order.indexOf("habit_completion"));
    }

    @Test
    public void decode_refusesFilesThatAreNotBackups() {
        assertReason(BackupException.Reason.NOT_A_BACKUP, "hello");
        assertReason(BackupException.Reason.NOT_A_BACKUP, "");
        assertReason(BackupException.Reason.NOT_A_BACKUP, "[]");
        assertReason(BackupException.Reason.NOT_A_BACKUP, "{\"format\":\"something-else\"}");
        assertReason(BackupException.Reason.NOT_A_BACKUP, "{\"tables\":{}}");
    }

    @Test
    public void decode_refusesBackupsFromANewerVersion() {
        assertReason(BackupException.Reason.NEWER_VERSION,
                "{\"format\":\"nexora-backup\",\"formatVersion\":2,\"dbVersion\":4,\"tables\":{}}");
        assertReason(BackupException.Reason.NEWER_VERSION,
                "{\"format\":\"nexora-backup\",\"formatVersion\":1,\"dbVersion\":5,\"tables\":{}}");
    }

    @Test
    public void decode_refusesDamagedStructure() {
        String head = "{\"format\":\"nexora-backup\",\"formatVersion\":1,\"dbVersion\":4,";
        assertReason(BackupException.Reason.CORRUPT, head + "\"tables\":5}");
        assertReason(BackupException.Reason.CORRUPT, head + "\"x\":1}");
        assertReason(BackupException.Reason.CORRUPT, head + "\"tables\":{\"task\":{}}}");
        assertReason(BackupException.Reason.CORRUPT, head + "\"tables\":{\"task\":[1]}}");
        assertReason(BackupException.Reason.CORRUPT, head + "\"tables\":{\"task\":[{\"id\":[1]}]}}");
        assertReason(BackupException.Reason.CORRUPT, head + "\"tables\":{\"task\":[{\"id\":{}}]}}");
        assertReason(BackupException.Reason.CORRUPT,
                "{\"format\":\"nexora-backup\",\"formatVersion\":\"1\",\"dbVersion\":4,\"tables\":{}}");
        assertReason(BackupException.Reason.CORRUPT,
                "{\"format\":\"nexora-backup\",\"formatVersion\":0,\"dbVersion\":4,\"tables\":{}}");
    }

    @Test
    public void decode_toleratesWhatAnOlderOrOddFileLacks() {
        String text = "﻿{\"format\":\"nexora-backup\",\"formatVersion\":1,\"dbVersion\":3,"
                + "\"tables\":{\"task\":[{\"id\":1,\"done\":true,\"extra\":null}],\"unknown_table\":[{\"a\":1}]}}";
        BackupSnapshot back = BackupCodec.decode(text, 4);
        assertEquals(3, back.dbVersion);
        assertEquals("", back.appVersion);
        assertEquals(0L, back.createdAtMillis);
        assertEquals(1, back.count("task"));
        assertEquals(1L, back.tables.get("task").get(0).get("done")); // true becomes 1
        assertNull(back.tables.get("task").get(0).get("extra"));
        assertEquals(0, back.count("budget"));
        assertFalse(back.tables.containsKey("unknown_table"));
    }

    @Test
    public void encode_isTextThatIsSafeToOpenAnywhere() {
        String text = BackupCodec.encode(sample());
        assertTrue(text.startsWith("{\"format\":\"nexora-backup\""));
        assertNotEquals(-1, text.indexOf("\\n")); // the line break inside a title is escaped
    }
}
