package com.nexora.app.core.money;

import androidx.annotation.NonNull;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Immutable money amount stored as whole minor units (centimes for MAD).
 * Never use float/double for money; arithmetic here is exact and fails loudly on overflow.
 */
public final class Money implements Comparable<Money> {

    private final long minorUnits;
    private final CurrencyCode currency;

    private Money(long minorUnits, @NonNull CurrencyCode currency) {
        this.minorUnits = minorUnits;
        this.currency = Objects.requireNonNull(currency, "currency");
    }

    @NonNull
    public static Money ofMinor(long minorUnits, @NonNull CurrencyCode currency) {
        return new Money(minorUnits, currency);
    }

    @NonNull
    public static Money zero(@NonNull CurrencyCode currency) {
        return new Money(0L, currency);
    }

    public long minorUnits() {
        return minorUnits;
    }

    @NonNull
    public CurrencyCode currency() {
        return currency;
    }

    /** Exact decimal value, e.g. 12345 minor MAD → 123.45. */
    @NonNull
    public BigDecimal toBigDecimal() {
        return BigDecimal.valueOf(minorUnits, currency.fractionDigits());
    }

    /** @throws ArithmeticException on overflow; @throws IllegalArgumentException on currency mismatch */
    @NonNull
    public Money plus(@NonNull Money other) {
        requireSameCurrency(other);
        return new Money(Math.addExact(minorUnits, other.minorUnits), currency);
    }

    /** @throws ArithmeticException on overflow; @throws IllegalArgumentException on currency mismatch */
    @NonNull
    public Money minus(@NonNull Money other) {
        requireSameCurrency(other);
        return new Money(Math.subtractExact(minorUnits, other.minorUnits), currency);
    }

    @NonNull
    public Money negate() {
        return new Money(Math.negateExact(minorUnits), currency);
    }

    public boolean isZero() {
        return minorUnits == 0L;
    }

    public boolean isPositive() {
        return minorUnits > 0L;
    }

    public boolean isNegative() {
        return minorUnits < 0L;
    }

    @Override
    public int compareTo(@NonNull Money other) {
        requireSameCurrency(other);
        return Long.compare(minorUnits, other.minorUnits);
    }

    private void requireSameCurrency(@NonNull Money other) {
        if (currency != other.currency) {
            throw new IllegalArgumentException(
                    "Currency mismatch: " + currency.code() + " vs " + other.currency.code());
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Money)) return false;
        Money money = (Money) o;
        return minorUnits == money.minorUnits && currency == money.currency;
    }

    @Override
    public int hashCode() {
        return Objects.hash(minorUnits, currency);
    }

    @NonNull
    @Override
    public String toString() {
        return toBigDecimal().toPlainString() + " " + currency.code();
    }
}
