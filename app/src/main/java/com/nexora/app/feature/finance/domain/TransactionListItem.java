package com.nexora.app.feature.finance.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.feature.finance.data.FinanceTransactionEntity;

import java.util.Objects;

/** One row of the transactions list: a day header (with that day's net) or a transaction. */
public final class TransactionListItem {

    public enum Type { DAY_HEADER, TRANSACTION }

    @NonNull public final Type type;
    /** Epoch day of a DAY_HEADER. */
    public final int day;
    /** Income minus expenses of a DAY_HEADER's day, in minor units. */
    public final long dayNetMinor;
    @Nullable public final FinanceTransactionEntity transaction;

    private TransactionListItem(@NonNull Type type, int day, long dayNetMinor,
                                @Nullable FinanceTransactionEntity transaction) {
        this.type = type;
        this.day = day;
        this.dayNetMinor = dayNetMinor;
        this.transaction = transaction;
    }

    @NonNull
    public static TransactionListItem dayHeader(int day, long netMinor) {
        return new TransactionListItem(Type.DAY_HEADER, day, netMinor, null);
    }

    @NonNull
    public static TransactionListItem transaction(@NonNull FinanceTransactionEntity transaction) {
        return new TransactionListItem(Type.TRANSACTION, transaction.date, 0L, transaction);
    }

    @NonNull
    public String key() {
        return type == Type.DAY_HEADER ? "d:" + day : "t:" + Objects.requireNonNull(transaction).id;
    }

    public boolean sameContent(@NonNull TransactionListItem o) {
        if (type != o.type) return false;
        if (type == Type.DAY_HEADER) return day == o.day && dayNetMinor == o.dayNetMinor;
        return Objects.requireNonNull(transaction).sameContent(Objects.requireNonNull(o.transaction));
    }
}
