package com.nexora.app.feature.backup.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The spreadsheet exports. */
public class CsvExportsTest {

    private static final int DAY = (int) LocalDate.of(2026, 3, 16).toEpochDay();
    private static final String BOM = "﻿";

    // ---- escaping ----

    @Test
    public void plainText_isLeftAlone() {
        assertEquals("Lunch", CsvWriter.field("Lunch"));
        assertEquals("", CsvWriter.field(null));
        assertEquals("", CsvWriter.field(""));
    }

    @Test
    public void textWithTheSeparatorAQuoteOrALineBreak_isQuoted() {
        assertEquals("\"a;b\"", CsvWriter.field("a;b"));
        assertEquals("\"say \"\"hi\"\"\"", CsvWriter.field("say \"hi\""));
        assertEquals("\"two\nlines\"", CsvWriter.field("two\nlines"));
        assertEquals("\"two\r\nlines\"", CsvWriter.field("two\r\nlines"));
        assertEquals("a,b", CsvWriter.field("a,b")); // a comma is not the separator
    }

    @Test
    public void textThatCouldRunAsAFormula_isMadeHarmless() {
        assertEquals("'=SUM(A1:A9)", CsvWriter.field("=SUM(A1:A9)"));
        assertEquals("'+1", CsvWriter.field("+1"));
        assertEquals("'-50 refund", CsvWriter.field("-50 refund"));
        assertEquals("'@cmd", CsvWriter.field("@cmd"));
        assertEquals("'\tx", CsvWriter.field("\tx"));
        assertEquals("\"'=a;b\"", CsvWriter.field("=a;b"));
        assertEquals("a=b", CsvWriter.field("a=b")); // only a leading character matters
    }

    @Test
    public void aFile_startsWithAByteOrderMark_andUsesWindowsLineEnds() {
        String csv = new CsvWriter().row(Arrays.asList("a", "b")).row(Arrays.asList("1", null)).build();
        assertEquals(BOM + "a;b\r\n1;\r\n", csv);
    }

    // ---- transactions ----

    @Test
    public void transactions_header_andRows() {
        List<CsvExports.TransactionRow> rows = Arrays.asList(
                new CsvExports.TransactionRow(DAY, "EXPENSE", "Food", 12345L, "Lunch"),
                new CsvExports.TransactionRow(DAY - 1, "INCOME", "Salary", 500000L, null),
                new CsvExports.TransactionRow(DAY - 2, "EXPENSE", "Other", 5L, "a;b \"c\""));
        assertEquals(BOM + "Date;Type;Category;Amount (MAD);Note\r\n"
                        + "2026-03-16;Expense;Food;123.45;Lunch\r\n"
                        + "2026-03-15;Income;Salary;5000.00;\r\n"
                        + "2026-03-14;Expense;Other;0.05;\"a;b \"\"c\"\"\"\r\n",
                CsvExports.transactions(rows));
    }

    @Test
    public void transactions_aMissingCategoryIsEmpty() {
        String csv = CsvExports.transactions(Collections.singletonList(
                new CsvExports.TransactionRow(DAY, "EXPENSE", null, 100L, "")));
        assertTrue(csv.endsWith("2026-03-16;Expense;;1.00;\r\n"));
    }

    @Test
    public void transactions_noRows_isJustTheHeader() {
        assertEquals(BOM + "Date;Type;Category;Amount (MAD);Note\r\n", CsvExports.transactions(new ArrayList<>()));
    }

    // ---- tasks ----

    @Test
    public void tasks_header_andRows() {
        ZoneId utc = ZoneId.of("UTC");
        long reminder = LocalDate.of(2026, 3, 16).atTime(8, 30).atZone(utc).toInstant().toEpochMilli();
        long done = LocalDate.of(2026, 3, 17).atTime(18, 5).atZone(utc).toInstant().toEpochMilli();
        List<CsvExports.TaskRow> rows = Arrays.asList(
                new CsvExports.TaskRow("Pay rent", "Before the 5th", "Personal", "HIGH", "IN_PROGRESS", DAY,
                        9 * 60 + 5, reminder, null),
                new CsvExports.TaskRow("=bad", null, null, "LOW", "COMPLETED", null, null, null, done));
        assertEquals(BOM + "Title;Description;Category;Priority;Status;Due date;Start time;Reminder;Completed\r\n"
                        + "Pay rent;Before the 5th;Personal;High;In progress;2026-03-16;09:05;2026-03-16 08:30;\r\n"
                        + "'=bad;;;Low;Completed;;;;2026-03-17 18:05\r\n",
                CsvExports.tasks(rows, utc));
    }

    @Test
    public void tasks_timesUseTheGivenTimeZone() {
        long utcMidnight = LocalDate.of(2026, 3, 16).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli();
        String csv = CsvExports.tasks(Collections.singletonList(new CsvExports.TaskRow("t", "", "c", "LOW", "PENDING",
                null, null, utcMidnight, null)), ZoneId.of("Asia/Tokyo"));
        assertTrue(csv.contains("2026-03-16 09:00"));
    }

    @Test
    public void tasks_noRows_isJustTheHeader() {
        assertEquals(BOM + "Title;Description;Category;Priority;Status;Due date;Start time;Reminder;Completed\r\n",
                CsvExports.tasks(new ArrayList<>(), ZoneId.of("UTC")));
    }

    @Test
    public void prettyNames() {
        assertEquals("In progress", CsvExports.pretty("IN_PROGRESS"));
        assertEquals("Urgent", CsvExports.pretty("URGENT"));
        assertEquals("", CsvExports.pretty(null));
        assertEquals("", CsvExports.pretty(""));
    }
}
