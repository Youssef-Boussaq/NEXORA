package com.nexora.app.feature.finance.ui;

import androidx.annotation.NonNull;

import com.nexora.app.feature.finance.domain.TransactionType;

/** The values currently in the transaction editor. The ViewModel publishes copies, never this instance. */
public final class TransactionForm {

    @NonNull public TransactionType type = TransactionType.EXPENSE;
    /** What the user typed; parsed only when saving. */
    @NonNull public String amountText = "";
    /** 0 until the categories have loaded and a default is chosen. */
    public long categoryId;
    public long accountId = com.nexora.app.feature.finance.data.AccountEntity.DEFAULT_ID;
    public int date;
    @NonNull public String note = "";

    @NonNull
    public TransactionForm copy() {
        TransactionForm c = new TransactionForm();
        c.type = type;
        c.amountText = amountText;
        c.categoryId = categoryId;
        c.accountId = accountId;
        c.date = date;
        c.note = note;
        return c;
    }
}
