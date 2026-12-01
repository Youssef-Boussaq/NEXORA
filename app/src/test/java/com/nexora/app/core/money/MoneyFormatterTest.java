package com.nexora.app.core.money;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.text.DecimalFormatSymbols;
import java.util.Locale;

public class MoneyFormatterTest {

    private static Money mad(long minor) {
        return Money.ofMinor(minor, CurrencyCode.MAD);
    }

    @Test
    public void format_english_usesCommaGroupingAndDotDecimals() {
        MoneyFormatter formatter = new MoneyFormatter(Locale.US);
        assertEquals("1,234.56 MAD", formatter.format(mad(123_456)));
        assertEquals("0.05 MAD", formatter.format(mad(5)));
        assertEquals("12.00 MAD", formatter.format(mad(1_200)));
        assertEquals("-12.00 MAD", formatter.format(mad(-1_200)));
    }

    @Test
    public void format_french_usesLocaleSeparators() {
        Locale fr = Locale.FRANCE;
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(fr);
        String expected = "1" + symbols.getGroupingSeparator() + "234" + symbols.getDecimalSeparator() + "56 MAD";
        assertEquals(expected, new MoneyFormatter(fr).format(mad(123_456)));
    }

    @Test
    public void formatSigned_addsExplicitSign() {
        MoneyFormatter formatter = new MoneyFormatter(Locale.US);
        assertEquals("+12.50 MAD", formatter.formatSigned(mad(1_250)));
        assertEquals("−12.50 MAD", formatter.formatSigned(mad(-1_250)));
        assertEquals("0.00 MAD", formatter.formatSigned(mad(0)));
    }

    @Test
    public void parseThenFormat_roundTripsExactly() {
        MoneyParser.Result parsed = MoneyParser.parse("999999999.99", CurrencyCode.MAD);
        assertEquals("999,999,999.99 MAD", new MoneyFormatter(Locale.US).format(parsed.money()));
    }
}
