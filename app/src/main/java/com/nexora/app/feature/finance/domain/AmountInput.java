package com.nexora.app.feature.finance.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.core.money.CurrencyCode;
import com.nexora.app.core.money.MoneyParser;

/** Turns text typed in an amount field into minor units, or says why it is not acceptable. */
public final class AmountInput {

    /** Either {@link #minor} or {@link #error} is set, never both. */
    public static final class Result {
        @Nullable public final Long minor;
        @Nullable public final AmountError error;

        private Result(@Nullable Long minor, @Nullable AmountError error) {
            this.minor = minor;
            this.error = error;
        }

        public boolean isValid() {
            return error == null;
        }
    }

    private AmountInput() {
    }

    /**
     * @param allowZero true for an opening balance (0 is fine); false for transactions and budgets, which
     *                  need an amount greater than zero
     */
    @NonNull
    public static Result parse(@Nullable String text, boolean allowZero) {
        MoneyParser.Result parsed = MoneyParser.parse(text, CurrencyCode.DEFAULT);
        if (!parsed.isSuccess()) {
            return new Result(null, map(parsed.error()));
        }
        long minor = parsed.money().minorUnits();
        if (minor == 0 && !allowZero) {
            return new Result(null, AmountError.ZERO);
        }
        return new Result(minor, null);
    }

    private static AmountError map(@Nullable MoneyParser.Error error) {
        if (error == null) {
            return AmountError.INVALID;
        }
        switch (error) {
            case EMPTY: return AmountError.EMPTY;
            case TOO_MANY_DECIMALS: return AmountError.TOO_MANY_DECIMALS;
            case NEGATIVE: return AmountError.NEGATIVE;
            case TOO_LARGE: return AmountError.TOO_LARGE;
            default: return AmountError.INVALID;
        }
    }
}
