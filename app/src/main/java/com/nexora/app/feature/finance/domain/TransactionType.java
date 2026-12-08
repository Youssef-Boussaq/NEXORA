package com.nexora.app.feature.finance.domain;

/** Whether a transaction brings money in or takes it out. Stored in the database by {@link #name()}. */
public enum TransactionType {
    INCOME,
    EXPENSE
}
