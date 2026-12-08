package com.nexora.app.feature.finance.ui;

import android.Manifest;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.core.notification.ReminderPermissions;
import com.nexora.app.core.ui.ChipUtils;
import com.nexora.app.databinding.FragmentBudgetEditorBinding;
import com.nexora.app.di.ViewModelFactory;
import com.nexora.app.feature.finance.domain.MonthKey;

import java.time.format.TextStyle;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

/** Add or edit a monthly budget (overall or for one expense category). */
public class BudgetEditorFragment extends Fragment {

    private FragmentBudgetEditorBinding binding;
    private BudgetEditorViewModel viewModel;
    private boolean rendering;
    private List<BudgetEditorViewModel.Option> shownOptions;
    private boolean editing;

    private final ActivityResultLauncher<String> notificationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> { });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentBudgetEditorBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(NexoraApp.container(requireContext())))
                .get(BudgetEditorViewModel.class);
        viewModel.start(requireArguments().getLong("budgetId", 0L), requireArguments().getInt("month", 0));

        binding.toolbar.inflateMenu(R.menu.editor_toolbar);
        binding.toolbar.setNavigationOnClickListener(v -> close());
        binding.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_delete) {
                confirmDelete();
                return true;
            }
            return false;
        });
        binding.groupCategory.setOnCheckedStateChangeListener((group, ids) -> {
            Object tag = ChipUtils.checkedTag(group);
            if (!rendering && tag instanceof Long) viewModel.setCategory((Long) tag);
        });
        binding.inputLimit.addTextChangedListener(new TransactionEditorFragment.SimpleWatcher(text -> {
            if (!rendering) viewModel.setLimitText(text);
        }));
        binding.buttonSave.setOnClickListener(v -> {
            viewModel.save();
            askForNotificationPermission();
        });

        viewModel.isEditing().observe(getViewLifecycleOwner(), isEditing -> {
            editing = isEditing;
            binding.toolbar.setTitle(isEditing ? R.string.budget_editor_edit_title : R.string.budget_editor_new_title);
            binding.toolbar.getMenu().findItem(R.id.action_delete).setVisible(isEditing);
        });
        viewModel.getOptions().observe(getViewLifecycleOwner(), this::renderOptions);
        viewModel.getForm().observe(getViewLifecycleOwner(), form -> {
            rendering = true;
            ChipUtils.check(binding.groupCategory, form.categoryId);
            Editable current = binding.inputLimit.getText();
            if (current == null || !current.toString().equals(form.limitText)) {
                binding.inputLimit.setText(form.limitText);
                binding.inputLimit.setSelection(form.limitText.length());
            }
            rendering = false;
        });
        viewModel.getLimitError().observe(getViewLifecycleOwner(), error ->
                binding.layoutLimit.setError(error == null ? null : getString(FinanceUi.amountError(error))));
        viewModel.getCloseEvents().observe(getViewLifecycleOwner(), event -> {
            if (event.getContentIfNotHandled() != null) close();
        });
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            Integer message = event.getContentIfNotHandled();
            if (message != null) Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
        });
    }

    private void renderOptions(@NonNull List<BudgetEditorViewModel.Option> options) {
        binding.budgetMonth.setText(monthTitle(viewModel.getMonth()));
        if (options.equals(shownOptions)) {
            return;
        }
        shownOptions = options;
        binding.groupCategory.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        for (BudgetEditorViewModel.Option option : options) {
            String label = option.name == null ? getString(R.string.budget_overall) : option.name;
            ChipUtils.add(binding.groupCategory, inflater, label, option.categoryId)
                    .setEnabled(!editing);
        }
        boolean none = options.isEmpty();
        binding.noFreeCategory.setVisibility(none ? View.VISIBLE : View.GONE);
        binding.buttonSave.setEnabled(!none);
        BudgetEditorViewModel.Form form = viewModel.getForm().getValue();
        if (form != null) {
            rendering = true;
            ChipUtils.check(binding.groupCategory, form.categoryId);
            rendering = false;
        }
    }

    @NonNull
    private String monthTitle(int monthKey) {
        if (monthKey == 0) return "";
        YearMonth ym = MonthKey.toYearMonth(monthKey);
        String name = ym.getMonth().getDisplayName(TextStyle.FULL, Locale.getDefault());
        return name.substring(0, 1).toUpperCase(Locale.getDefault()) + name.substring(1) + " " + ym.getYear();
    }

    /** Budget alerts are notifications, so ask once for the permission where the system requires it. */
    private void askForNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && !ReminderPermissions.canPostNotifications(requireContext())) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.budget_delete_title)
                .setMessage(R.string.budget_delete_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> viewModel.delete())
                .show();
    }

    private void close() {
        NavHostFragment.findNavController(this).navigateUp();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        shownOptions = null;
        super.onDestroyView();
    }
}
