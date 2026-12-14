package com.nexora.app.feature.security.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.databinding.DialogPinBinding;
import com.nexora.app.databinding.FragmentSecurityBinding;
import com.nexora.app.di.ViewModelFactory;
import com.nexora.app.feature.security.domain.AppLock;
import com.nexora.app.feature.security.domain.AutoLockTimeout;
import com.nexora.app.feature.security.domain.PinPolicy;

/** App lock settings: turn the PIN on or off, change it, and choose when and how it applies. */
public class SecurityFragment extends Fragment {

    private FragmentSecurityBinding binding;
    private SecurityViewModel viewModel;
    private boolean rendering;
    @Nullable private AlertDialog pinDialog;
    @Nullable private DialogPinBinding pinBinding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSecurityBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(NexoraApp.container(requireContext())))
                .get(SecurityViewModel.class);

        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.switchAppLock.setOnClickListener(v -> {
            AppLock.State current = viewModel.getState().getValue();
            boolean enabled = current != null && current.enabled;
            binding.switchAppLock.setChecked(enabled); // it flips only after the PIN step succeeded
            showPinDialog(enabled ? SecurityViewModel.Action.DISABLE : SecurityViewModel.Action.ENABLE);
        });
        binding.buttonChangePin.setOnClickListener(v -> showPinDialog(SecurityViewModel.Action.CHANGE));
        binding.lockTimeoutGroup.setOnCheckedStateChangeListener((group, ids) -> {
            if (rendering || ids.isEmpty()) return;
            int id = ids.get(0);
            viewModel.setTimeout(id == R.id.timeout_immediately ? AutoLockTimeout.IMMEDIATELY
                    : id == R.id.timeout_five_minutes ? AutoLockTimeout.FIVE_MINUTES
                    : id == R.id.timeout_fifteen_minutes ? AutoLockTimeout.FIFTEEN_MINUTES
                    : AutoLockTimeout.ONE_MINUTE);
        });
        binding.switchBiometric.setOnCheckedChangeListener((button, checked) -> {
            if (!rendering) viewModel.setBiometricEnabled(checked);
        });
        binding.switchHideContent.setOnCheckedChangeListener((button, checked) -> {
            if (!rendering) viewModel.setHideContent(checked);
        });

        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getResults().observe(getViewLifecycleOwner(), event -> {
            SecurityViewModel.Result result = event.getContentIfNotHandled();
            if (result != null) onPinResult(result);
        });
    }

    private void render(@NonNull AppLock.State state) {
        rendering = true;
        binding.switchAppLock.setChecked(state.enabled);
        binding.securityOptions.setVisibility(state.enabled ? View.VISIBLE : View.GONE);
        binding.lockTimeoutGroup.check(state.timeout == AutoLockTimeout.IMMEDIATELY ? R.id.timeout_immediately
                : state.timeout == AutoLockTimeout.FIVE_MINUTES ? R.id.timeout_five_minutes
                : state.timeout == AutoLockTimeout.FIFTEEN_MINUTES ? R.id.timeout_fifteen_minutes
                : R.id.timeout_one_minute);
        boolean fingerprint = BiometricAuth.isAvailable(requireContext());
        binding.biometricBlock.setVisibility(fingerprint ? View.VISIBLE : View.GONE);
        binding.switchBiometric.setChecked(fingerprint && state.biometricEnabled);
        binding.switchHideContent.setChecked(state.hideContent);
        rendering = false;
    }

    private void showPinDialog(@NonNull SecurityViewModel.Action action) {
        DialogPinBinding dialogBinding = DialogPinBinding.inflate(getLayoutInflater());
        boolean askCurrent = action != SecurityViewModel.Action.ENABLE;
        boolean askNew = action != SecurityViewModel.Action.DISABLE;
        dialogBinding.layoutCurrentPin.setVisibility(askCurrent ? View.VISIBLE : View.GONE);
        dialogBinding.layoutNewPin.setVisibility(askNew ? View.VISIBLE : View.GONE);
        dialogBinding.layoutRepeatPin.setVisibility(askNew ? View.VISIBLE : View.GONE);
        if (action == SecurityViewModel.Action.CHANGE) {
            dialogBinding.pinMessage.setVisibility(View.GONE);
        } else {
            dialogBinding.pinMessage.setText(action == SecurityViewModel.Action.ENABLE
                    ? R.string.pin_dialog_enable_message : R.string.pin_dialog_disable_message);
        }
        int title = action == SecurityViewModel.Action.ENABLE ? R.string.pin_dialog_enable_title
                : action == SecurityViewModel.Action.CHANGE ? R.string.pin_dialog_change_title
                : R.string.pin_dialog_disable_title;
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(action == SecurityViewModel.Action.DISABLE ? R.string.action_turn_off
                        : R.string.action_save, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            dialogBinding.layoutCurrentPin.setError(null);
            dialogBinding.layoutNewPin.setError(null);
            dialogBinding.layoutRepeatPin.setError(null);
            String current = String.valueOf(dialogBinding.inputCurrentPin.getText());
            String pin = String.valueOf(dialogBinding.inputNewPin.getText());
            String repeat = String.valueOf(dialogBinding.inputRepeatPin.getText());
            switch (action) {
                case ENABLE: viewModel.enable(pin, repeat); break;
                case CHANGE: viewModel.changePin(current, pin, repeat); break;
                default: viewModel.disable(current); break;
            }
        }));
        dialog.setOnDismissListener(d -> {
            if (pinDialog == dialog) {
                pinDialog = null;
                pinBinding = null;
            }
        });
        pinDialog = dialog;
        pinBinding = dialogBinding;
        dialog.show();
    }

    private void onPinResult(@NonNull SecurityViewModel.Result result) {
        if (result.isSuccess()) {
            if (pinDialog != null) pinDialog.dismiss();
            int message = result.action == SecurityViewModel.Action.ENABLE ? R.string.pin_enabled
                    : result.action == SecurityViewModel.Action.CHANGE ? R.string.pin_changed : R.string.pin_disabled;
            Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT).show();
            return;
        }
        if (pinBinding == null) {
            return;
        }
        if (result.invalid != null) {
            (result.invalid == PinPolicy.Error.MISMATCH ? pinBinding.layoutRepeatPin : pinBinding.layoutNewPin)
                    .setError(getString(pinErrorText(result.invalid)));
        } else if (result.wrongCurrent) {
            pinBinding.layoutCurrentPin.setError(getString(R.string.pin_error_wrong_current));
        } else if (result.pausedForMillis > 0) {
            long seconds = Math.max(1, (result.pausedForMillis + 999) / 1000);
            pinBinding.layoutCurrentPin.setError(getString(R.string.pin_error_paused, seconds / 60, seconds % 60));
        } else {
            Snackbar.make(binding.getRoot(), R.string.error_generic, Snackbar.LENGTH_LONG).show();
        }
    }

    private static int pinErrorText(@NonNull PinPolicy.Error error) {
        switch (error) {
            case TOO_SHORT: return R.string.pin_error_too_short;
            case TOO_LONG: return R.string.pin_error_too_long;
            case NOT_DIGITS: return R.string.pin_error_not_digits;
            case TOO_SIMPLE: return R.string.pin_error_too_simple;
            default: return R.string.pin_error_mismatch;
        }
    }

    @Override
    public void onDestroyView() {
        if (pinDialog != null) {
            pinDialog.dismiss();
            pinDialog = null;
            pinBinding = null;
        }
        binding = null;
        super.onDestroyView();
    }
}
