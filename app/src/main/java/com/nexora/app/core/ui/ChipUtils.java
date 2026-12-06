package com.nexora.app.core.ui;

import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.nexora.app.R;

/** Helpers for single-choice chip groups whose chips carry a value in their tag. */
public final class ChipUtils {

    private ChipUtils() {
    }

    @NonNull
    public static Chip add(@NonNull ChipGroup group, @NonNull LayoutInflater inflater,
                           @NonNull CharSequence text, @Nullable Object tag) {
        Chip chip = (Chip) inflater.inflate(R.layout.item_choice_chip, group, false);
        chip.setId(View.generateViewId());
        chip.setText(text);
        chip.setTag(tag);
        group.addView(chip);
        return chip;
    }

    /** Checks the chip whose tag equals {@code tag}, or clears the selection when none matches. */
    public static void check(@NonNull ChipGroup group, @Nullable Object tag) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof Chip && java.util.Objects.equals(child.getTag(), tag)) {
                if (group.getCheckedChipId() != child.getId()) {
                    group.check(child.getId());
                }
                return;
            }
        }
        group.clearCheck();
    }

    /** Tag of the checked chip, or null when nothing is checked. */
    @Nullable
    public static Object checkedTag(@NonNull ChipGroup group) {
        int id = group.getCheckedChipId();
        if (id == View.NO_ID) {
            return null;
        }
        View chip = group.findViewById(id);
        return chip == null ? null : chip.getTag();
    }
}
