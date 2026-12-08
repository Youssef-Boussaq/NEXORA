package com.nexora.app.feature.finance.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Field-level validation outcome for the transaction form, plus the parsed amount when it was valid. */
public final class TransactionValidationResult {

    public enum CategoryError { REQUIRED, WRONG_TYPE }
    public enum DateError { IN_FUTURE }
    public enum NoteError { TOO_LONG }

    @Nullable public final AmountError amount;
    /** The amount in minor units; set only when {@link #amount} is null. */
    @Nullable public final Long amountMinor;
    @Nullable public final CategoryError category;
    @Nullable public final DateError date;
    @Nullable public final NoteError note;

    public TransactionValidationResult(@Nullable AmountError amount, @Nullable Long amountMinor,
                                       @Nullable CategoryError category, @Nullable DateError date,
                                       @Nullable NoteError note) {
        this.amount = amount;
        this.amountMinor = amountMinor;
        this.category = category;
        this.date = date;
        this.note = note;
    }

    @NonNull
    public static TransactionValidationResult valid() {
        return new TransactionValidationResult(null, null, null, null, null);
    }

    public boolean isValid() {
        return amount == null && category == null && date == null && note == null;
    }
}
