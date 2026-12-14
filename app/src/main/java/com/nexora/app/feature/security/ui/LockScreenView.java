package com.nexora.app.feature.security.ui;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.color.MaterialColors;
import com.nexora.app.R;
import com.nexora.app.databinding.ViewLockScreenBinding;

/**
 * Full-screen cover with a PIN pad. It sits above the whole app, so nothing underneath can be seen or
 * touched while it is showing. All logic lives in {@link LockViewModel}.
 */
public class LockScreenView extends FrameLayout {

    private final ViewLockScreenBinding binding;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private LockViewModel viewModel;
    private Runnable onErased;
    private int shownLength = -1;
    @Nullable private CancellationSignal prompt;
    private boolean resumed;

    public LockScreenView(@NonNull Context context) {
        this(context, null);
    }

    public LockScreenView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        binding = ViewLockScreenBinding.inflate(LayoutInflater.from(context), this);
        setBackgroundColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface));
        setClickable(true);
        setFocusable(true);
        ViewCompat.setOnApplyWindowInsetsListener(this, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    /**
     * Connects the view to its view model.
     *
     * @param onErased called after "Forgot PIN" erased everything, to restart the app
     */
    public void bind(@NonNull LockViewModel viewModel, @NonNull LifecycleOwner owner, @NonNull Runnable onErased) {
        this.viewModel = viewModel;
        this.onErased = onErased;
        int[] digitKeys = {R.id.key_0, R.id.key_1, R.id.key_2, R.id.key_3, R.id.key_4,
                R.id.key_5, R.id.key_6, R.id.key_7, R.id.key_8, R.id.key_9};
        for (int digit = 0; digit < digitKeys.length; digit++) {
            final int value = digit;
            findViewById(digitKeys[digit]).setOnClickListener(v -> viewModel.onDigit(value));
        }
        binding.keyBackspace.setOnClickListener(v -> viewModel.onBackspace());
        binding.buttonFingerprint.setOnClickListener(v -> startBiometric());
        binding.buttonForgot.setOnClickListener(v -> confirmErase());

        viewModel.getState().observe(owner, this::render);
        viewModel.getErased().observe(owner, event -> {
            if (event.getContentIfNotHandled() != null) this.onErased.run();
        });
        viewModel.getEraseFailed().observe(owner, event -> {
            if (event.getContentIfNotHandled() != null) {
                binding.lockError.setText(R.string.lock_erase_failed);
            }
        });
    }

    /** Call from the activity's onResume / onPause so the fingerprint prompt only appears while visible. */
    public void onResume() {
        resumed = true;
        if (getVisibility() == VISIBLE && viewModel != null) {
            viewModel.refresh();
            startBiometric();
        }
    }

    public void onPause() {
        resumed = false;
        cancelBiometric();
        handler.removeCallbacksAndMessages(null);
    }

    /** Call when the cover is shown or hidden. */
    public void onShownChanged(boolean shown) {
        if (shown && viewModel != null) {
            viewModel.refresh();
            if (resumed) startBiometric();
        } else {
            cancelBiometric();
        }
    }

    private void render(@NonNull LockViewModel.UiState state) {
        buildDots(state.pinLength);
        for (int i = 0; i < binding.pinDots.getChildCount(); i++) {
            binding.pinDots.getChildAt(i).setActivated(i < state.entered);
        }
        binding.pinDots.setContentDescription(getContext().getString(R.string.lock_pin_progress,
                state.entered, state.pinLength));

        long secondsLeft = 0;
        handler.removeCallbacks(tick);
        if (state.pausedUntilMillis > 0) {
            secondsLeft = Math.max(1, (state.pausedUntilMillis - viewModel.nowMillis() + 999) / 1000);
            binding.lockError.setText(getContext().getString(R.string.lock_paused, secondsLeft / 60, secondsLeft % 60));
            handler.postDelayed(tick, 1000);
        } else if (state.wrongPin) {
            binding.lockError.setText(getResources().getQuantityString(R.plurals.lock_wrong_pin,
                    state.attemptsLeft, state.attemptsLeft));
        } else {
            binding.lockError.setText("");
        }

        boolean keysEnabled = !state.busy && state.pausedUntilMillis == 0;
        for (int i = 0; i < binding.keyGrid.getChildCount(); i++) {
            binding.keyGrid.getChildAt(i).setEnabled(keysEnabled);
        }
        binding.buttonFingerprint.setVisibility(
                state.biometricEnabled && BiometricAuth.isAvailable(getContext()) ? VISIBLE : GONE);
        binding.buttonForgot.setEnabled(!state.busy);
    }

    private final Runnable tick = () -> {
        if (viewModel != null) viewModel.refresh();
    };

    private void buildDots(int length) {
        if (length == shownLength) {
            return;
        }
        shownLength = length;
        binding.pinDots.removeAllViews();
        int size = getResources().getDimensionPixelSize(R.dimen.pin_dot_size);
        int margin = getResources().getDimensionPixelSize(R.dimen.space_xs);
        for (int i = 0; i < length; i++) {
            View dot = new View(getContext());
            dot.setBackgroundResource(R.drawable.bg_pin_dot);
            dot.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMargins(margin / 2, 0, margin / 2, 0);
            binding.pinDots.addView(dot, params);
        }
    }

    private void startBiometric() {
        if (Build.VERSION.SDK_INT < 29 || viewModel == null || prompt != null || getVisibility() != VISIBLE
                || !resumed) {
            return;
        }
        LockViewModel.UiState state = viewModel.getState().getValue();
        if (state == null || !state.biometricEnabled) {
            return;
        }
        if (!(getContext() instanceof Activity)) {
            return;
        }
        prompt = BiometricAuth.authenticate((Activity) getContext(), () -> {
            prompt = null;
            viewModel.onBiometricSuccess();
        });
    }

    private void cancelBiometric() {
        if (prompt != null) {
            prompt.cancel();
            prompt = null;
        }
    }

    private void confirmErase() {
        new MaterialAlertDialogBuilder(getContext())
                .setTitle(R.string.lock_erase_title)
                .setMessage(R.string.lock_erase_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.lock_erase_confirm, (dialog, which) -> viewModel.eraseEverything())
                .show();
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null);
        cancelBiometric();
        super.onDetachedFromWindow();
    }
}
