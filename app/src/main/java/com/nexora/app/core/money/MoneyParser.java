package com.nexora.app.core.money;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * Parses user-typed amounts ("12", "12.5", "12,50", "1 234,56") into {@link Money} without floating point.
 * Accepts '.' or ',' as decimal separator and ignores spaces. Negative amounts are rejected:
 * the income/expense type carries the sign.
 */
public final class MoneyParser {

    /** Largest accepted amount in minor units (999 999 999.99 for 2-digit currencies). */
    public static final long MAX_MINOR_UNITS = 99_999_999_999L;

    public enum Error { EMPTY, INVALID_FORMAT, TOO_MANY_DECIMALS, NEGATIVE, TOO_LARGE }

    /** Outcome of a parse: exactly one of {@link #money()} or {@link #error()} is non-null. */
    public static final class Result {
        @Nullable private final Money money;
        @Nullable private final Error error;

        private Result(@Nullable Money money, @Nullable Error error) {
            this.money = money;
            this.error = error;
        }

        public boolean isSuccess() {
            return money != null;
        }

        @Nullable
        public Money money() {
            return money;
        }

        @Nullable
        public Error error() {
            return error;
        }
    }

    private static final Pattern NUMBER = Pattern.compile("\\d+(\\.\\d+)?");
    private static final Pattern WHITESPACE = Pattern.compile("[\\s\\u00A0\\u202F]");

    private MoneyParser() {
    }

    @NonNull
    public static Result parse(@Nullable String input, @NonNull CurrencyCode currency) {
        if (input == null) {
            return fail(Error.EMPTY);
        }
        String text = WHITESPACE.matcher(input).replaceAll("");
        if (text.isEmpty()) {
            return fail(Error.EMPTY);
        }
        if (text.startsWith("-")) {
            return fail(Error.NEGATIVE);
        }
        if (text.startsWith("+")) {
            text = text.substring(1);
        }
        text = text.replace(',', '.');
        if (!NUMBER.matcher(text).matches()) {
            return fail(Error.INVALID_FORMAT);
        }
        BigDecimal value = new BigDecimal(text);
        if (value.scale() > currency.fractionDigits()) {
            return fail(Error.TOO_MANY_DECIMALS);
        }
        BigDecimal minor = value.movePointRight(currency.fractionDigits());
        if (minor.compareTo(BigDecimal.valueOf(MAX_MINOR_UNITS)) > 0) {
            return fail(Error.TOO_LARGE);
        }
        return new Result(Money.ofMinor(minor.longValueExact(), currency), null);
    }

    private static Result fail(@NonNull Error error) {
        return new Result(null, error);
    }
}
