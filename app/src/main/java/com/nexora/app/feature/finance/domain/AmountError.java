package com.nexora.app.feature.finance.domain;

/** Why a typed amount was rejected. */
public enum AmountError {
    EMPTY,
    INVALID,
    TOO_MANY_DECIMALS,
    NEGATIVE,
    TOO_LARGE,
    /** A valid number, but zero where a positive amount is required. */
    ZERO
}
