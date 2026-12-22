package com.nexora.app.feature.finance.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.nexora.app.feature.finance.domain.TransactionType;

/**
 * One income or expense. The amount is always positive; the type says which way the money moves.
 * Money is stored as whole minor units (centimes), never as a floating-point number.
 * The table is called {@code transactions} because TRANSACTION is an SQL keyword.
 */
@Entity(
        tableName = "transactions",
        foreignKeys = @ForeignKey(
                entity = FinanceCategoryEntity.class,
                parentColumns = "id",
                childColumns = "categoryId",
                onDelete = ForeignKey.RESTRICT),
        indices = {
                @Index("date"),
                @Index(value = {"type", "date"}),
                @Index(value = {"categoryId", "date"}),
                @Index(value = "uuid", unique = true)
        })
public class FinanceTransactionEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String uuid = "";

    @NonNull
    public TransactionType type = TransactionType.EXPENSE;

    /** Amount in minor units (centimes), always greater than zero. */
    public long amountMinor;

    /** ISO currency code, see {@link com.nexora.app.core.money.CurrencyCode}. */
    @NonNull
    public String currency = "MAD";

    public long categoryId;

    /** The account the money went in or out of. Account 1, the main account, unless the user chose another. */
    @androidx.room.ColumnInfo(defaultValue = "1")
    public long accountId = AccountEntity.DEFAULT_ID;

    /** The day of the transaction, as {@code LocalDate.toEpochDay()}. */
    public int date;

    @NonNull
    public String note = "";

    public long createdAt;

    public long updatedAt;

    @NonNull
    public FinanceTransactionEntity copy() {
        FinanceTransactionEntity c = new FinanceTransactionEntity();
        c.id = id;
        c.uuid = uuid;
        c.type = type;
        c.amountMinor = amountMinor;
        c.currency = currency;
        c.categoryId = categoryId;
        c.accountId = accountId;
        c.date = date;
        c.note = note;
        c.createdAt = createdAt;
        c.updatedAt = updatedAt;
        return c;
    }

    /** Field-by-field comparison, used by list diffing. */
    public boolean sameContent(@NonNull FinanceTransactionEntity o) {
        return id == o.id
                && amountMinor == o.amountMinor
                && categoryId == o.categoryId
                && accountId == o.accountId
                && date == o.date
                && createdAt == o.createdAt
                && updatedAt == o.updatedAt
                && type == o.type
                && uuid.equals(o.uuid)
                && currency.equals(o.currency)
                && note.equals(o.note);
    }
}
