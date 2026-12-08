package com.nexora.app.feature.finance.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.nexora.app.R;
import com.nexora.app.core.money.CurrencyCode;
import com.nexora.app.core.money.Money;
import com.nexora.app.core.money.MoneyFormatter;
import com.nexora.app.feature.finance.domain.AmountError;
import com.nexora.app.feature.finance.domain.TransactionType;

import java.util.Locale;

/** Presentation helpers shared by the Finance screens and the Dashboard card. */
public final class FinanceUi {

    private FinanceUi() {
    }

    @NonNull
    public static String money(long minor) {
        return new MoneyFormatter(Locale.getDefault()).format(Money.ofMinor(minor, CurrencyCode.DEFAULT));
    }

    @NonNull
    public static String signedMoney(long minor) {
        return new MoneyFormatter(Locale.getDefault()).formatSigned(Money.ofMinor(minor, CurrencyCode.DEFAULT));
    }

    /** Amount without the currency code, for tight spaces where the currency is already obvious. */
    @NonNull
    public static String plain(long minor) {
        String full = money(minor);
        String suffix = " " + CurrencyCode.DEFAULT.code();
        return full.endsWith(suffix) ? full.substring(0, full.length() - suffix.length()) : full;
    }

    @NonNull
    public static String signedPlain(long minor) {
        String full = signedMoney(minor);
        String suffix = " " + CurrencyCode.DEFAULT.code();
        return full.endsWith(suffix) ? full.substring(0, full.length() - suffix.length()) : full;
    }

    /** "+" for income and "−" for expenses, so meaning never depends on colour alone. */
    @NonNull
    public static String transactionAmount(@NonNull TransactionType type, long minor) {
        return signedMoney(type == TransactionType.INCOME ? minor : -minor);
    }

    @StringRes
    public static int typeLabel(@NonNull TransactionType type) {
        return type == TransactionType.INCOME ? R.string.transaction_type_income : R.string.transaction_type_expense;
    }

    @StringRes
    public static int amountError(@NonNull AmountError error) {
        switch (error) {
            case EMPTY: return R.string.error_amount_empty;
            case ZERO: return R.string.error_amount_zero;
            case NEGATIVE: return R.string.error_amount_negative;
            case TOO_MANY_DECIMALS: return R.string.error_amount_decimals;
            case TOO_LARGE: return R.string.error_amount_too_large;
            case INVALID:
            default: return R.string.error_amount_invalid;
        }
    }

    @Nullable
    public static Integer amountErrorOrNull(@Nullable AmountError error) {
        return error == null ? null : amountError(error);
    }
}
