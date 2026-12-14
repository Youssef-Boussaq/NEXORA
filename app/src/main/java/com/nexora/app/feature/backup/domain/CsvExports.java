package com.nexora.app.feature.backup.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.core.money.CurrencyCode;
import com.nexora.app.core.money.Money;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** The two spreadsheet exports: transactions and tasks. Dates are written as yyyy-MM-dd so they sort. */
public final class CsvExports {

    /** One transaction with its category name. */
    public static final class TransactionRow {
        public final int epochDay;
        public final String type;
        @Nullable public final String category;
        public final long amountMinor;
        @Nullable public final String note;

        public TransactionRow(int epochDay, @NonNull String type, @Nullable String category, long amountMinor,
                              @Nullable String note) {
            this.epochDay = epochDay;
            this.type = type;
            this.category = category;
            this.amountMinor = amountMinor;
            this.note = note;
        }
    }

    /** One task with its category name. */
    public static final class TaskRow {
        @Nullable public final String title;
        @Nullable public final String description;
        @Nullable public final String category;
        public final String priority;
        public final String status;
        @Nullable public final Integer dueEpochDay;
        @Nullable public final Integer startMinutes;
        @Nullable public final Long reminderAtMillis;
        @Nullable public final Long completedAtMillis;

        public TaskRow(@Nullable String title, @Nullable String description, @Nullable String category,
                       @NonNull String priority, @NonNull String status, @Nullable Integer dueEpochDay,
                       @Nullable Integer startMinutes, @Nullable Long reminderAtMillis,
                       @Nullable Long completedAtMillis) {
            this.title = title;
            this.description = description;
            this.category = category;
            this.priority = priority;
            this.status = status;
            this.dueEpochDay = dueEpochDay;
            this.startMinutes = startMinutes;
            this.reminderAtMillis = reminderAtMillis;
            this.completedAtMillis = completedAtMillis;
        }
    }

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT);

    private CsvExports() {
    }

    @NonNull
    public static String transactions(@NonNull List<TransactionRow> rows) {
        CsvWriter csv = new CsvWriter().row(Arrays.asList("Date", "Type", "Category", "Amount (MAD)", "Note"));
        for (TransactionRow row : rows) {
            csv.row(Arrays.asList(
                    LocalDate.ofEpochDay(row.epochDay).toString(),
                    pretty(row.type),
                    row.category,
                    Money.ofMinor(row.amountMinor, CurrencyCode.DEFAULT).toBigDecimal().toPlainString(),
                    row.note));
        }
        return csv.build();
    }

    @NonNull
    public static String tasks(@NonNull List<TaskRow> rows, @NonNull ZoneId zone) {
        CsvWriter csv = new CsvWriter().row(Arrays.asList("Title", "Description", "Category", "Priority", "Status",
                "Due date", "Start time", "Reminder", "Completed"));
        for (TaskRow row : rows) {
            List<String> cells = new ArrayList<>();
            cells.add(row.title);
            cells.add(row.description);
            cells.add(row.category);
            cells.add(pretty(row.priority));
            cells.add(pretty(row.status));
            cells.add(row.dueEpochDay == null ? null : LocalDate.ofEpochDay(row.dueEpochDay).toString());
            cells.add(row.startMinutes == null ? null
                    : String.format(Locale.ROOT, "%02d:%02d", row.startMinutes / 60, row.startMinutes % 60));
            cells.add(dateTime(row.reminderAtMillis, zone));
            cells.add(dateTime(row.completedAtMillis, zone));
            csv.row(cells);
        }
        return csv.build();
    }

    @Nullable
    private static String dateTime(@Nullable Long millis, @NonNull ZoneId zone) {
        return millis == null ? null : DATE_TIME.format(Instant.ofEpochMilli(millis).atZone(zone));
    }

    /** IN_PROGRESS becomes "In progress". */
    @NonNull
    static String pretty(@Nullable String name) {
        if (name == null || name.isEmpty()) {
            return "";
        }
        String lower = name.replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }
}
