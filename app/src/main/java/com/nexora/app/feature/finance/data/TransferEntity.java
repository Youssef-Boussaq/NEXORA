package com.nexora.app.feature.finance.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** Money moved from one account to another. It changes the two balances but never income, expenses or budgets. */
@Entity(tableName = "transfer", indices = {@Index("fromAccountId"), @Index("toAccountId"), @Index("date")})
public class TransferEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public long fromAccountId;

    public long toAccountId;

    /** Always greater than zero. */
    public long amountMinor;

    /** The day, as {@code LocalDate.toEpochDay()}. */
    public int date;

    @NonNull
    public String note = "";

    public long createdAt;

    @NonNull
    public TransferEntity copy() {
        TransferEntity c = new TransferEntity();
        c.id = id;
        c.fromAccountId = fromAccountId;
        c.toAccountId = toAccountId;
        c.amountMinor = amountMinor;
        c.date = date;
        c.note = note;
        c.createdAt = createdAt;
        return c;
    }
}
