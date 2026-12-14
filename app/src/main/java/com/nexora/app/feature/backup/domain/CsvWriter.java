package com.nexora.app.feature.backup.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

/**
 * Builds CSV text that Excel opens correctly in a French or Arabic regional setting: columns are separated by
 * semicolons, the file starts with a byte-order mark so accents show properly, and amounts use a plain dot.
 * Text that a spreadsheet could run as a formula (starting with = + - @) is made harmless.
 */
public final class CsvWriter {

    public static final char SEPARATOR = ';';
    public static final String BOM = ByteOrderMark.MARK;
    private static final String NEWLINE = "\r\n";

    private final StringBuilder out = new StringBuilder(BOM);

    /** Adds one line. Every value is written as text; null is empty. */
    public CsvWriter row(@NonNull List<String> values) {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) out.append(SEPARATOR);
            out.append(field(values.get(i)));
        }
        out.append(NEWLINE);
        return this;
    }

    @NonNull
    public String build() {
        return out.toString();
    }

    /** One escaped field. Quoted when it holds the separator, a quote or a line break. */
    @NonNull
    public static String field(@Nullable String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String text = neutralise(value);
        boolean quote = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == SEPARATOR || c == '"' || c == '\n' || c == '\r') {
                quote = true;
                break;
            }
        }
        if (!quote) {
            return text;
        }
        return '"' + text.replace("\"", "\"\"") + '"';
    }

    /** A leading = + - @ (or tab/carriage return) would be run as a formula: put an apostrophe in front. */
    @NonNull
    static String neutralise(@NonNull String value) {
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + value;
        }
        return value;
    }
}
