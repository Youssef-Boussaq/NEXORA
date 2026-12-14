package com.nexora.app.feature.settings.ui;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.core.money.CurrencyCode;
import com.nexora.app.core.money.Money;
import com.nexora.app.databinding.FragmentSettingsBinding;
import com.nexora.app.di.ViewModelFactory;
import com.nexora.app.feature.settings.data.UserProfileEntity;

/** Name, appearance, opening balance, notification settings and about. */
public class SettingsFragment extends Fragment {

    private static final String KEY_FILLED = "filled";

    private FragmentSettingsBinding binding;
    private SettingsViewModel viewModel;
    private boolean rendering;
    /** The fields are filled from the profile once; afterwards what the user types is kept. */
    private boolean filled;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        filled = savedInstanceState != null && savedInstanceState.getBoolean(KEY_FILLED);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(NexoraApp.container(requireContext())))
                .get(SettingsViewModel.class);

        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.buttonSaveName.setOnClickListener(v ->
                viewModel.saveName(String.valueOf(binding.inputName.getText())));
        binding.buttonSaveOpening.setOnClickListener(v ->
                viewModel.saveOpeningBalance(String.valueOf(binding.inputOpening.getText())));
        binding.buttonData.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.dataFragment));
        binding.buttonSecurity.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.securityFragment));
        binding.buttonNotifications.setOnClickListener(v -> startActivity(
                new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName())));
        binding.themeGroup.setOnCheckedStateChangeListener((group, ids) -> {
            if (rendering || ids.isEmpty()) return;
            int id = ids.get(0);
            viewModel.setThemeMode(id == R.id.theme_light ? UserProfileEntity.THEME_LIGHT
                    : id == R.id.theme_dark ? UserProfileEntity.THEME_DARK : UserProfileEntity.THEME_SYSTEM);
        });
        binding.aboutText.setText(getString(R.string.settings_about_message, versionName()));

        viewModel.getProfile().observe(getViewLifecycleOwner(), this::fill);
        viewModel.getThemeMode().observe(getViewLifecycleOwner(), mode -> {
            rendering = true;
            binding.themeGroup.check(UserProfileEntity.THEME_LIGHT.equals(mode) ? R.id.theme_light
                    : UserProfileEntity.THEME_DARK.equals(mode) ? R.id.theme_dark : R.id.theme_system);
            rendering = false;
        });
        viewModel.getNameTooLong().observe(getViewLifecycleOwner(), tooLong ->
                binding.layoutName.setError(tooLong ? getString(R.string.error_name_too_long) : null));
        viewModel.getOpeningError().observe(getViewLifecycleOwner(), error ->
                binding.layoutOpening.setError(error == null ? null : getString(AmountMessages.of(error))));
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            Integer message = event.getContentIfNotHandled();
            if (message != null) Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT).show();
        });
    }

    private void fill(@Nullable UserProfileEntity profile) {
        if (filled || profile == null) {
            return;
        }
        filled = true;
        binding.inputName.setText(profile.displayName);
        binding.inputOpening.setText(Money.ofMinor(profile.openingBalanceMinor, CurrencyCode.DEFAULT)
                .toBigDecimal().toPlainString());
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(KEY_FILLED, filled);
    }

    @NonNull
    private String versionName() {
        try {
            String name = requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0).versionName;
            return name == null ? "" : name;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
