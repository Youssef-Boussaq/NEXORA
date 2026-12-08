package com.nexora.app.feature.finance.data;

import androidx.annotation.NonNull;
import androidx.sqlite.db.SupportSQLiteDatabase;

/** The default finance categories. Used by the create callback and by the 3 → 4 migration. */
public final class FinanceCategorySeed {

    private static final String[] INCOME = {"Salary", "Freelance", "Business", "Investments", "Other"};
    private static final String[] EXPENSE = {
            "Food", "Transportation", "Shopping", "Education", "Health", "Entertainment", "Bills", "Other"};

    private FinanceCategorySeed() {
    }

    public static void insertDefaults(@NonNull SupportSQLiteDatabase db) {
        for (String name : INCOME) {
            insert(db, name, "INCOME");
        }
        for (String name : EXPENSE) {
            insert(db, name, "EXPENSE");
        }
    }

    private static void insert(SupportSQLiteDatabase db, String name, String type) {
        db.execSQL("INSERT OR IGNORE INTO finance_category (name, type, iconKey, colorKey, isDefault) "
                        + "VALUES (?, ?, ?, ?, 1)",
                new Object[]{name, type, name.toLowerCase(java.util.Locale.ROOT), "default"});
    }
}
