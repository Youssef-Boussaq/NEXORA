package com.nexora.app.feature.backup.domain;

import androidx.annotation.NonNull;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything in a backup: a few facts about it, and the rows of each table by column name. */
public final class BackupSnapshot {

    /** Tables in the order they can be filled (parents before the rows that point to them). */
    public static final List<String> TABLES = java.util.Arrays.asList(
            "user_profile", "task_category", "finance_category", "account", "habit", "task", "subtask",
            "habit_completion", "transactions", "transfer", "budget", "savings_goal", "recurring_transaction");

    public final int dbVersion;
    @NonNull public final String appVersion;
    public final long createdAtMillis;
    @NonNull public final Map<String, List<Map<String, Object>>> tables;

    public BackupSnapshot(int dbVersion, @NonNull String appVersion, long createdAtMillis,
                          @NonNull Map<String, List<Map<String, Object>>> tables) {
        this.dbVersion = dbVersion;
        this.appVersion = appVersion;
        this.createdAtMillis = createdAtMillis;
        this.tables = new LinkedHashMap<>(tables);
    }

    public int count(@NonNull String table) {
        List<Map<String, Object>> rows = tables.get(table);
        return rows == null ? 0 : rows.size();
    }

    /** The numbers shown before a restore. */
    public static final class Summary {
        public final long createdAtMillis;
        public final String appVersion;
        public final int tasks;
        public final int habits;
        public final int transactions;
        public final int budgets;

        Summary(long createdAtMillis, String appVersion, int tasks, int habits, int transactions, int budgets) {
            this.createdAtMillis = createdAtMillis;
            this.appVersion = appVersion;
            this.tasks = tasks;
            this.habits = habits;
            this.transactions = transactions;
            this.budgets = budgets;
        }
    }

    @NonNull
    public Summary summary() {
        return new Summary(createdAtMillis, appVersion, count("task"), count("habit"), count("transactions"),
                count("budget"));
    }
}
