package com.nexora.app.core.json;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class JsonTest {

    private static void assertRejected(String text) {
        try {
            Json.parse(text);
            fail("should be rejected: " + text);
        } catch (Json.JsonException expected) {
            // fine
        }
    }

    @Test
    public void roundTrip_keepsEveryKindOfValue() {
        Map<String, Object> inner = new LinkedHashMap<>();
        inner.put("n", 42L);
        inner.put("d", 1.5);
        inner.put("s", "héllo \"quoted\" \\ back\nline\ttab");
        inner.put("b", true);
        inner.put("nothing", null);
        inner.put("list", new ArrayList<Object>(Arrays.asList(1L, "two", null, false)));
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("inner", inner);
        root.put("empty", new LinkedHashMap<String, Object>());
        root.put("emptyList", new ArrayList<Object>());

        Object back = Json.parse(Json.write(root));
        assertEquals(root, back);
    }

    @Test
    public void write_escapesQuotesBackslashesAndControlCharacters() {
        assertEquals("\"a\\\"b\\\\c\\n\\r\\t\"", Json.write("a\"b\\c\n\r\t"));
        assertEquals("\"\\u0001\"", Json.write("\u0001"));
        assertEquals("\"é😀\"", Json.write("é😀"));
    }

    @Test
    public void write_integersStayIntegers() {
        assertEquals("[1,2,3,9223372036854775807]", Json.write(Arrays.asList(1, 2L, (short) 3, Long.MAX_VALUE)));
    }

    @Test
    public void write_refusesWhatJsonCannotHold() {
        for (Object bad : new Object[]{Double.NaN, Double.POSITIVE_INFINITY, new Object()}) {
            try {
                Json.write(bad);
                fail("should refuse " + bad);
            } catch (Json.JsonException expected) {
                // fine
            }
        }
    }

    @Test
    public void parse_numbers() {
        assertEquals(12L, Json.parse("12"));
        assertEquals(-5L, Json.parse("-5"));
        assertEquals(0L, Json.parse("0"));
        assertEquals(1.5, Json.parse("1.5"));
        assertEquals(1000.0, Json.parse("1e3"));
        assertEquals(-0.25, Json.parse("-2.5E-1"));
        assertEquals(Long.MAX_VALUE, Json.parse("9223372036854775807"));
        assertEquals(Long.MIN_VALUE, Json.parse("-9223372036854775808"));
    }

    @Test
    public void parse_literalsAndWhitespace() {
        assertEquals(Boolean.TRUE, Json.parse(" true "));
        assertEquals(Boolean.FALSE, Json.parse("\nfalse\r\n"));
        assertNull(Json.parse("null"));
        assertEquals(Arrays.asList(1L, 2L), Json.parse(" [ 1 , 2 ] "));
    }

    @Test
    public void parse_unicodeEscapesAndSurrogatePairs() {
        assertEquals("é", Json.parse("\"\\u00e9\""));
        assertEquals("😀", Json.parse("\"\\ud83d\\ude00\""));
        assertEquals("/", Json.parse("\"\\/\""));
        assertEquals("a\"b", Json.parse("\"a\\\"b\""));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void parse_objectsKeepTheirOrder_andTheLastDuplicateWins() {
        Map<String, Object> map = (Map<String, Object>) Json.parse("{\"b\":1,\"a\":2,\"b\":3}");
        assertEquals(Arrays.asList("b", "a"), new ArrayList<>(map.keySet()));
        assertEquals(3L, map.get("b"));
    }

    @Test
    public void parse_rejectsBrokenText() {
        for (String bad : new String[]{"", "   ", "{", "}", "[1,]", "[,1]", "{\"a\":1,}", "{\"a\" 1}", "{a:1}",
                "tru", "nul", "\"abc", "\"a\\qb\"", "\"\\u12\"", "[1] x", "1 2", "-", "1.", "1e", ".5",
                "9223372036854775808", "\"line\nbreak\""}) {
            assertRejected(bad);
        }
    }

    @Test
    public void parse_refusesAbsurdNesting() {
        StringBuilder deep = new StringBuilder();
        for (int i = 0; i < 200; i++) deep.append('[');
        for (int i = 0; i < 200; i++) deep.append(']');
        assertRejected(deep.toString());

        StringBuilder ok = new StringBuilder();
        for (int i = 0; i < 20; i++) ok.append('[');
        for (int i = 0; i < 20; i++) ok.append(']');
        assertTrue(Json.parse(ok.toString()) instanceof List);
    }
}
