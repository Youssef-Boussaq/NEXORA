package com.nexora.app.feature.settings.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.databinding.FragmentOnboardingBinding;
import com.nexora.app.di.ViewModelFactory;

/** The first-launch screen. Both fields are optional and it can be skipped. */
public class OnboardingFragment extends Fragment {

    private FragmentOnboardingBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentOnboardingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        OnboardingViewModel viewModel = new ViewModelProvider(this,
                new ViewModelFactory(NexoraApp.container(requireContext()))).get(OnboardingViewModel.class);

        // Back leaves the app rather than showing the Dashboard without having started.
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        requireActivity().finish();
                    }
                });

        binding.buttonStart.setOnClickListener(v -> viewModel.start(
                String.valueOf(binding.inputName.getText()), String.valueOf(binding.inputOpening.getText())));
        binding.buttonSkip.setOnClickListener(v -> viewModel.skip());

        viewModel.getErrors().observe(getViewLifecycleOwner(), errors -> {
            binding.layoutName.setError(errors.nameTooLong ? getString(R.string.error_name_too_long) : null);
            binding.layoutOpening.setError(errors.opening == null ? null : getString(AmountMessages.of(errors.opening)));
        });
        viewModel.getDoneEvents().observe(getViewLifecycleOwner(), event -> {
            if (event.getContentIfNotHandled() != null) {
                NavHostFragment.findNavController(this).popBackStack();
            }
        });
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            Integer message = event.getContentIfNotHandled();
            if (message != null) Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
