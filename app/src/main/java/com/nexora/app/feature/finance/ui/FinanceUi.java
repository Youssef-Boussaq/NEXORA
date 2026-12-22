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

    /** Colour of a category colour key, or 0 for "default" (the normal icon colour). */
    public static int categoryColor(@NonNull android.content.Context context, @Nullable String key) {
        int res = categoryColorRes(key);
        return res == 0 ? 0 : context.getColor(res);
    }

    public static int categoryColorRes(@Nullable String key) {
        if (key == null) return 0;
        switch (key) {
            case "indigo": return R.color.nx_cat_indigo;
            case "teal": return R.color.nx_cat_teal;
            case "amber": return R.color.nx_cat_amber;
            case "red": return R.color.nx_cat_red;
            case "green": return R.color.nx_cat_green;
            case "blue": return R.color.nx_cat_blue;
            case "pink": return R.color.nx_cat_pink;
            case "slate": return R.color.nx_cat_slate;
            default: return 0;
        }
    }

    public static final String[] COLOR_KEYS = {"indigo", "teal", "amber", "red", "green", "blue", "pink", "slate"};
    public static final String[] ICON_KEYS = {"wallet", "trending_up", "tasks", "bar_chart", "home", "schedule", "settings", "lock"};

    @StringRes
    public static int colorName(@NonNull String key) {
        switch (key) {
            case "indigo": return R.string.color_indigo;
            case "teal": return R.string.color_teal;
            case "amber": return R.string.color_amber;
            case "red": return R.string.color_red;
            case "green": return R.string.color_green;
            case "blue": return R.string.color_blue;
            case "pink": return R.string.color_pink;
            default: return R.string.color_slate;
        }
    }

    /** Icon of a category icon key; the built-in categories (keys such as "food") get the wallet. */
    public static int categoryIcon(@Nullable String key) {
        if (key == null) return R.drawable.ic_wallet;
        switch (key) {
            case "trending_up": return R.drawable.ic_trending_up;
            case "tasks": return R.drawable.ic_tasks;
            case "bar_chart": return R.drawable.ic_bar_chart;
            case "home": return R.drawable.ic_home;
            case "schedule": return R.drawable.ic_schedule;
            case "settings": return R.drawable.ic_settings;
            case "lock": return R.drawable.ic_lock;
            default: return R.drawable.ic_wallet;
        }
    }

    @StringRes
    public static int accountTypeLabel(@NonNull com.nexora.app.feature.finance.domain.AccountType type) {
        switch (type) {
            case BANK: return R.string.account_type_bank;
            case CARD: return R.string.account_type_card;
            case SAVINGS: return R.string.account_type_savings;
            case CASH:
            default: return R.string.account_type_cash;
        }
    }
}
