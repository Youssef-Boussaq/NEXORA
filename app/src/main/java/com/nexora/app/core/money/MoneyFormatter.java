package com.nexora.app.core.money;

import androidx.annotation.NonNull;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Formats {@link Money} for display, e.g. "1 234,56 MAD" (fr) or "1,234.56 MAD" (en). */
public final class MoneyFormatter {

    private final Locale locale;

    public MoneyFormatter(@NonNull Locale locale) {
        this.locale = locale;
    }

    /** Amount with currency code; negative amounts get a leading minus. */
    @NonNull
    public String format(@NonNull Money money) {
        return number(money).format(money.toBigDecimal()) + " " + money.currency().code();
    }

    /** Amount with an explicit sign: "+12,00 MAD", "−12,00 MAD", or "0,00 MAD". */
    @NonNull
    public String formatSigned(@NonNull Money money) {
        String abs = number(money).format(money.toBigDecimal().abs()) + " " + money.currency().code();
        if (money.isPositive()) return "+" + abs;
        if (money.isNegative()) return "−" + abs; // true minus sign, reads better than a hyphen
        return abs;
    }

    @NonNull
    private DecimalFormat number(@NonNull Money money) {
        // DecimalFormat is not thread-safe, so build one per call (cheap compared to UI work).
        int digits = money.currency().fractionDigits();
        DecimalFormat format = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(locale));
        format.setMinimumFractionDigits(digits);
        format.setMaximumFractionDigits(digits);
        format.setParseBigDecimal(true);
        return format;
    }
}
