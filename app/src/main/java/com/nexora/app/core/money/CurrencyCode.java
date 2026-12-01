package com.nexora.app.core.money;

import androidx.annotation.NonNull;

/** Supported currencies. MAD is the default; more can be added later without schema changes (stored by code). */
public enum CurrencyCode {
    MAD("MAD", 2);

    public static final CurrencyCode DEFAULT = MAD;

    private final String code;
    private final int fractionDigits;

    CurrencyCode(String code, int fractionDigits) {
        this.code = code;
        this.fractionDigits = fractionDigits;
    }

    /** ISO 4217 code, e.g. "MAD". This is the value stored in the database. */
    @NonNull
    public String code() {
        return code;
    }

    /** Number of minor-unit digits (2 for MAD: 1 MAD = 100 centimes). */
    public int fractionDigits() {
        return fractionDigits;
    }

    @NonNull
    public static CurrencyCode fromCode(@NonNull String code) {
        for (CurrencyCode c : values()) {
            if (c.code.equals(code)) {
                return c;
            }
        }
        throw new IllegalArgumentException("Unsupported currency: " + code);
    }
}
