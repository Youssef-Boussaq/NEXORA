package com.nexora.app.feature.settings.ui;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.nexora.app.R;
import com.nexora.app.feature.finance.domain.AmountError;

/** Error texts for amount fields on the profile screens. */
final class AmountMessages {

    private AmountMessages() {
    }

    @StringRes
    static int of(@NonNull AmountError error) {
        switch (error) {
            case EMPTY: return R.string.error_amount_empty;
            case ZERO: return R.string.error_amount_zero;
            case NEGATIVE: return R.string.error_amount_negative;
            case TOO_MANY_DECIMALS: return R.string.error_amount_decimals;
            case TOO_LARGE: return R.string.error_amount_too_large;
            case INVALID:
            default: return R.string.error_amount_invalid;
        }
    }
}
