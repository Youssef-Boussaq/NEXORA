package com.nexora.app.core.ui.components;

import android.content.Context;
import android.content.res.ColorStateList;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatTextView;

import com.google.android.material.color.MaterialColors;
import com.nexora.app.R;
import com.nexora.app.core.money.CurrencyCode;
import com.nexora.app.core.money.Money;
import com.nexora.app.core.money.MoneyFormatter;

import java.util.Locale;

/** Shows an amount held in minor units, with the currency and optionally a sign and income/expense colour. */
public final class AmountTextView extends AppCompatTextView {

    private final ColorStateList defaultColors;

    public AmountTextView(@NonNull Context context) {
        this(context, null);
    }

    public AmountTextView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        defaultColors = getTextColors();
        setFontFeatureSettings("tnum");
    }

    /** A plain amount, e.g. a balance. */
    public void setAmount(long minor) {
        setText(formatter().format(money(minor)));
        setTextColor(defaultColors);
    }

    /**
     * A signed amount: "+" or "−" in front, so the meaning never depends on colour alone.
     * Positive amounts are income-coloured and negative ones expense-coloured.
     */
    public void setSignedAmount(long minor) {
        setText(formatter().formatSigned(money(minor)));
        if (minor == 0) {
            setTextColor(defaultColors);
        } else {
            setTextColor(MaterialColors.getColor(this, minor > 0 ? R.attr.nxColorIncome : R.attr.nxColorExpense));
        }
    }

    private static Money money(long minor) {
        return Money.ofMinor(minor, CurrencyCode.DEFAULT);
    }

    private static MoneyFormatter formatter() {
        return new MoneyFormatter(Locale.getDefault());
    }
}
