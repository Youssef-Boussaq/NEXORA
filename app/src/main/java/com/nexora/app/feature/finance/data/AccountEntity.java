package com.nexora.app.feature.finance.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.nexora.app.feature.finance.domain.AccountType;

/**
 * A place where money is kept (cash, a bank account, a card). The first account, "Main account", always exists
 * and cannot be deleted; its opening balance is the one set in Settings and in the Finance menu, which is kept in
 * the profile, so the field here is only used by the other accounts.
 */
@Entity(tableName = "account")
public class AccountEntity {

    public static final long DEFAULT_ID = 1L;

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String name = "";

    @NonNull
    public AccountType type = AccountType.CASH;

    public long openingBalanceMinor;

    public boolean isDefault;

    public int sortOrder;

    @NonNull
    public AccountEntity copy() {
        AccountEntity c = new AccountEntity();
        c.id = id;
        c.name = name;
        c.type = type;
        c.openingBalanceMinor = openingBalanceMinor;
        c.isDefault = isDefault;
        c.sortOrder = sortOrder;
        return c;
    }
}
