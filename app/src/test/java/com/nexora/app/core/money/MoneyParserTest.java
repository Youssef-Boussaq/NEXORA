package com.nexora.app.core.money;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MoneyParserTest {

    private static long minor(String input) {
        MoneyParser.Result result = MoneyParser.parse(input, CurrencyCode.MAD);
        assertTrue("expected success for '" + input + "' but got " + result.error(), result.isSuccess());
        return result.money().minorUnits();
    }

    private static MoneyParser.Error error(String input) {
        MoneyParser.Result result = MoneyParser.parse(input, CurrencyCode.MAD);
        assertFalse("expected failure for '" + input + "'", result.isSuccess());
        assertNull(result.money());
        return result.error();
    }

    @Test
    public void parse_validInputs() {
        assertEquals(1_200, minor("12"));
        assertEquals(1_250, minor("12.5"));
        assertEquals(1_250, minor("12,50"));
        assertEquals(1, minor("0.01"));
        assertEquals(0, minor("0"));
        assertEquals(123_456, minor("1 234,56"));
        assertEquals(123_456, minor("1 234,56")); // non-breaking space
        assertEquals(1_000, minor("+10"));
        assertEquals(1_000, minor("  10  "));
    }

    @Test
    public void parse_maximum_isAccepted() {
        assertEquals(MoneyParser.MAX_MINOR_UNITS, minor("999999999.99"));
    }

    @Test
    public void parse_emptyInputs() {
        assertEquals(MoneyParser.Error.EMPTY, error(null));
        assertEquals(MoneyParser.Error.EMPTY, error(""));
        assertEquals(MoneyParser.Error.EMPTY, error("   "));
    }

    @Test
    public void parse_negative_isRejected() {
        assertEquals(MoneyParser.Error.NEGATIVE, error("-1"));
    }

    @Test
    public void parse_tooManyDecimals_isRejected() {
        assertEquals(MoneyParser.Error.TOO_MANY_DECIMALS, error("1.234"));
    }

    @Test
    public void parse_invalidFormats_areRejected() {
        assertEquals(MoneyParser.Error.INVALID_FORMAT, error("abc"));
        assertEquals(MoneyParser.Error.INVALID_FORMAT, error("1.2.3"));
        assertEquals(MoneyParser.Error.INVALID_FORMAT, error("1,234.56")); // mixed separators
        assertEquals(MoneyParser.Error.INVALID_FORMAT, error("."));
        assertEquals(MoneyParser.Error.INVALID_FORMAT, error("12."));
        assertEquals(MoneyParser.Error.INVALID_FORMAT, error("1e5"));
    }

    @Test
    public void parse_overMaximum_isRejected() {
        assertEquals(MoneyParser.Error.TOO_LARGE, error("1000000000"));
        assertEquals(MoneyParser.Error.TOO_LARGE, error("99999999999999999999999"));
    }
}
