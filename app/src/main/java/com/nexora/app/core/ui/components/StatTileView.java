package com.nexora.app.core.ui.components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.nexora.app.databinding.ViewStatTileBinding;

/** A card with a large number and a small label, e.g. "3 / Overdue". */
public final class StatTileView extends MaterialCardView {

    private final ViewStatTileBinding binding;

    public StatTileView(@NonNull Context context) {
        this(context, null);
    }

    public StatTileView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        binding = ViewStatTileBinding.inflate(LayoutInflater.from(context), this);
    }

    public void set(@NonNull CharSequence label, @NonNull CharSequence value) {
        binding.statLabel.setText(label);
        binding.statValue.setText(value);
        // Read as one phrase by screen readers: "Overdue: 3".
        setContentDescription(label + ": " + value);
    }

    /** Same as {@link #set(CharSequence, CharSequence)} but with a longer spoken form, e.g. including the currency. */
    public void set(@NonNull CharSequence label, @NonNull CharSequence value, @NonNull CharSequence spoken) {
        set(label, value);
        setContentDescription(label + ": " + spoken);
    }

    /** A smaller, single-line number that shrinks to fit narrow tiles (three across on a phone). */
    public void setCompact() {
        binding.statValue.setTextAppearance(com.nexora.app.R.style.TextAppearance_Nexora_Number_Compact);
        binding.statValue.setMaxLines(1);
        androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                binding.statValue, 12, 20, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        binding.statLabel.setMaxLines(1);
    }

    /** Colours the number, e.g. red for a non-zero overdue count. The label keeps its colour. */
    public void setValueColor(@ColorInt int color) {
        binding.statValue.setTextColor(color);
    }
}
