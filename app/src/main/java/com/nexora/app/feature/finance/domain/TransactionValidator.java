package com.nexora.app.feature.finance.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.feature.finance.data.FinanceCategoryEntity;

import java.time.LocalDate;

/** Validates the transaction form before it is saved. */
public final class TransactionValidator {

    public static final int MAX_NOTE_LENGTH = 200;

    private TransactionValidator() {
    }

    /**
     * @param category the chosen category, or null when none is chosen
     * @param date     the transaction day as an epoch day; it cannot be after {@code today}
     */
    @NonNull
    public static TransactionValidationResult validate(@Nullable String amountText, @NonNull TransactionType type,
                                                       @Nullable FinanceCategoryEntity category, int date,
                                                       @NonNull LocalDate today, @Nullable String note) {
        AmountInput.Result amount = AmountInput.parse(amountText, false);

        TransactionValidationResult.CategoryError categoryError = null;
        if (category == null) {
            categoryError = TransactionValidationResult.CategoryError.REQUIRED;
        } else if (category.type != type) {
            categoryError = TransactionValidationResult.CategoryError.WRONG_TYPE;
        }

        TransactionValidationResult.DateError dateError = date > today.toEpochDay()
                ? TransactionValidationResult.DateError.IN_FUTURE : null;

        TransactionValidationResult.NoteError noteError = note != null && note.trim().length() > MAX_NOTE_LENGTH
                ? TransactionValidationResult.NoteError.TOO_LONG : null;

        return new TransactionValidationResult(amount.error, amount.minor, categoryError, dateError, noteError);
    }
}
