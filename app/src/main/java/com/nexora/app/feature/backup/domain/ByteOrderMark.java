package com.nexora.app.feature.backup.domain;

import androidx.annotation.NonNull;

/** The invisible character some programs put at the start of a text file, and Excel needs for accents. */
final class ByteOrderMark {

    /** Built from its number, so the source file itself never contains the character. */
    static final String MARK = String.valueOf((char) 0xFEFF);

    private ByteOrderMark() {
    }

    @NonNull
    static String strip(@NonNull String text) {
        return text.startsWith(MARK) ? text.substring(1) : text;
    }
}
