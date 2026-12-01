package com.nexora.app.core.money;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.math.BigDecimal;

public class MoneyTest {

    private static Money mad(long minor) {
        return Money.ofMinor(minor, CurrencyCode.MAD);
    }

    @Test
    public void toBigDecimal_usesCurrencyFractionDigits() {
        assertEquals(new BigDecimal("123.45"), mad(12_345).toBigDecimal());
        assertEquals(new BigDecimal("0.01"), mad(1).toBigDecimal());
    }

    @Test
    public void plusAndMinus_areExact() {
        // 0.1 + 0.2 must be exactly 0.3 (the classic floating-point failure).
        assertEquals(mad(30), mad(10).plus(mad(20)));
        assertEquals(mad(-5), mad(10).minus(mad(15)));
    }

    @Test(expected = ArithmeticException.class)
    public void plus_overflow_throws() {
        mad(Long.MAX_VALUE).plus(mad(1));
    }

    @Test
    public void signChecks() {
        assertTrue(mad(0).isZero());
        assertTrue(mad(1).isPositive());
        assertTrue(mad(-1).isNegative());
        assertFalse(mad(1).isNegative());
        assertEquals(mad(-7), mad(7).negate());
    }

    @Test
    public void compareTo_ordersByAmount() {
        assertTrue(mad(100).compareTo(mad(200)) < 0);
        assertEquals(0, mad(100).compareTo(mad(100)));
    }

    @Test
    public void equals_requiresSameAmountAndCurrency() {
        assertEquals(mad(100), mad(100));
        assertEquals(mad(100).hashCode(), mad(100).hashCode());
        assertFalse(mad(100).equals(mad(101)));
    }

    @Test
    public void currency_fromCode_roundTrips() {
        assertEquals(CurrencyCode.MAD, CurrencyCode.fromCode("MAD"));
        assertEquals(CurrencyCode.MAD, CurrencyCode.DEFAULT);
    }

    @Test(expected = IllegalArgumentException.class)
    public void currency_fromUnknownCode_throws() {
        CurrencyCode.fromCode("XYZ");
    }
}
