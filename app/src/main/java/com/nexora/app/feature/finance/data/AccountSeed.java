package com.nexora.app.feature.finance.data;

import androidx.annotation.NonNull;
import androidx.sqlite.db.SupportSQLiteDatabase;

/** The account every install has. Used by the create callback, the 6 → 7 migration, restore and "Forgot PIN". */
public final class AccountSeed {

    private AccountSeed() {
    }

    public static void insertDefault(@NonNull SupportSQLiteDatabase db) {
        db.execSQL("INSERT OR IGNORE INTO account (id, name, type, openingBalanceMinor, isDefault, sortOrder) "
                + "VALUES (1, 'Main account', 'CASH', 0, 1, 0)");
    }
}
