package com.nexora.app.feature.finance.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.feature.finance.data.FinanceTransactionEntity;
import com.nexora.app.feature.tasks.domain.TaskSearch;

import java.util.Objects;

/** What the user typed to find transactions: words, an amount range, a date range and an account. */
public final class TransactionFilter {

    public static final long ANY_ACCOUNT = 0L;

    @NonNull public final String text;
    @Nullable public final Long minMinor;
    @Nullable public final Long maxMinor;
    @Nullable public final Integer fromDay;
    @Nullable public final Integer toDay;
    public final long accountId;

    public TransactionFilter(@Nullable String text, @Nullable Long minMinor, @Nullable Long maxMinor,
                             @Nullable Integer fromDay, @Nullable Integer toDay, long accountId) {
        this.text = text == null ? "" : text.trim();
        this.minMinor = minMinor;
        this.maxMinor = maxMinor;
        this.fromDay = fromDay;
        this.toDay = toDay;
        this.accountId = accountId;
    }

    @NonNull
    public static TransactionFilter none() {
        return new TransactionFilter("", null, null, null, null, ANY_ACCOUNT);
    }

    public boolean isActive() {
        return !text.isEmpty() || minMinor != null || maxMinor != null || fromDay != null || toDay != null
                || accountId != ANY_ACCOUNT;
    }

    /**
     * @param categoryName   name of the transaction's category, for the words
     * @param accountName    name of its account, for the words
     */
    public boolean matches(@NonNull FinanceTransactionEntity t, @Nullable String categoryName,
                           @Nullable String accountName) {
        if (accountId != ANY_ACCOUNT && t.accountId != accountId) return false;
        if (minMinor != null && t.amountMinor < minMinor) return false;
        if (maxMinor != null && t.amountMinor > maxMinor) return false;
        if (fromDay != null && t.date < fromDay) return false;
        if (toDay != null && t.date > toDay) return false;
        if (text.isEmpty()) return true;
        String haystack = TaskSearch.fold(t.note + "\n" + (categoryName == null ? "" : categoryName) + "\n"
                + (accountName == null ? "" : accountName));
        for (String word : text.split("\\s+")) {
            if (!haystack.contains(TaskSearch.fold(word))) return false;
        }
        return true;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TransactionFilter)) return false;
        TransactionFilter f = (TransactionFilter) o;
        return accountId == f.accountId && text.equals(f.text) && Objects.equals(minMinor, f.minMinor)
                && Objects.equals(maxMinor, f.maxMinor) && Objects.equals(fromDay, f.fromDay)
                && Objects.equals(toDay, f.toDay);
    }

    @Override
    public int hashCode() {
        return Objects.hash(text, minMinor, maxMinor, fromDay, toDay, accountId);
    }
}
