package com.nexora.app.core.ui.components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.nexora.app.R;
import com.nexora.app.databinding.ViewEmptyStateBinding;

/** Icon, a title, a sentence and an optional action button: the standard "nothing here yet" state. */
public final class EmptyStateView extends LinearLayout {

    private final ViewEmptyStateBinding binding;

    public EmptyStateView(@NonNull Context context) {
        this(context, null);
    }

    public EmptyStateView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        setGravity(android.view.Gravity.CENTER);
        int padding = getResources().getDimensionPixelSize(R.dimen.space_lg);
        setPadding(padding, padding, padding, padding);
        binding = ViewEmptyStateBinding.inflate(LayoutInflater.from(context), this);
    }

    /** @param actionLabel string resource of the button label, or 0 for no button */
    public void show(@DrawableRes int icon, @StringRes int title, @StringRes int message,
                     @StringRes int actionLabel, @Nullable OnClickListener action) {
        binding.emptyIcon.setImageResource(icon);
        binding.emptyTitle.setText(title);
        binding.emptyMessage.setText(message);
        if (actionLabel != 0 && action != null) {
            binding.emptyAction.setText(actionLabel);
            binding.emptyAction.setOnClickListener(action);
            binding.emptyAction.setVisibility(View.VISIBLE);
        } else {
            binding.emptyAction.setVisibility(View.GONE);
        }
    }
}
