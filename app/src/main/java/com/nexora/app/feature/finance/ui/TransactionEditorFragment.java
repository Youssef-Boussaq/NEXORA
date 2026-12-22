package com.nexora.app.feature.finance.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.chip.Chip;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.core.time.DateFormats;
import com.nexora.app.core.ui.ChipUtils;
import com.nexora.app.databinding.FragmentTransactionEditorBinding;
import com.nexora.app.di.ViewModelFactory;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.domain.TransactionType;
import com.nexora.app.feature.finance.domain.TransactionValidationResult;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

/** Add or edit one transaction. State lives in {@link TransactionEditorViewModel}; this class only draws it. */
public class TransactionEditorFragment extends Fragment {

    private enum DateChoice { TODAY, YESTERDAY, PICK }

    private FragmentTransactionEditorBinding binding;
    private TransactionEditorViewModel viewModel;
    private boolean rendering;
    private TransactionForm lastForm;
    private List<com.nexora.app.feature.finance.data.AccountEntity> shownAccounts;
    private List<Long> shownAccountIds;
    private List<FinanceCategoryEntity> shownCategories;
    private TransactionType shownCategoryType;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTransactionEditorBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(NexoraApp.container(requireContext())))
                .get(TransactionEditorViewModel.class);
        TransactionType preset = TransactionType.EXPENSE;
        String typeArg = requireArguments().getString("type");
        if (typeArg != null) {
            try {
                preset = TransactionType.valueOf(typeArg);
            } catch (IllegalArgumentException ignored) {
                // keep the default
            }
        }
        viewModel.start(requireArguments().getLong("transactionId", 0L), preset);

        binding.toolbar.inflateMenu(R.menu.editor_toolbar);
        binding.toolbar.setNavigationOnClickListener(v -> close());
        binding.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_delete) {
                confirmDelete();
                return true;
            }
            return false;
        });

        LayoutInflater inflater = getLayoutInflater();
        for (TransactionType type : TransactionType.values()) {
            ChipUtils.add(binding.groupType, inflater, getString(FinanceUi.typeLabel(type)), type);
        }
        ChipUtils.add(binding.groupDate, inflater, getString(R.string.date_today), DateChoice.TODAY);
        ChipUtils.add(binding.groupDate, inflater, getString(R.string.date_yesterday), DateChoice.YESTERDAY);
        ChipUtils.add(binding.groupDate, inflater, getString(R.string.due_pick), DateChoice.PICK)
                .setOnClickListener(v -> showDatePicker());

        binding.groupType.setOnCheckedStateChangeListener((group, ids) -> {
            Object tag = ChipUtils.checkedTag(group);
            if (!rendering && tag instanceof TransactionType) viewModel.setType((TransactionType) tag);
        });
        binding.groupAccount.setOnCheckedStateChangeListener((group, ids) -> {
            Object tag = ChipUtils.checkedTag(group);
            if (!rendering && tag instanceof Long) viewModel.setAccount((Long) tag);
        });
        viewModel.getAccounts().observe(getViewLifecycleOwner(), list -> {
            shownAccountIds = null;
            shownAccounts = list;
            TransactionForm current = viewModel.getForm().getValue();
            if (current != null) rebuildAccountChips(current);
        });
        binding.groupCategory.setOnCheckedStateChangeListener((group, ids) -> {
            Object tag = ChipUtils.checkedTag(group);
            if (!rendering && tag instanceof Long) viewModel.setCategory((Long) tag);
        });
        binding.groupDate.setOnCheckedStateChangeListener((group, ids) -> {
            Object tag = ChipUtils.checkedTag(group);
            if (rendering) return;
            long today = viewModel.today().toEpochDay();
            if (tag == DateChoice.TODAY) viewModel.setDate((int) today);
            if (tag == DateChoice.YESTERDAY) viewModel.setDate((int) today - 1);
        });
        binding.inputAmount.addTextChangedListener(new SimpleWatcher(text -> {
            if (!rendering) viewModel.setAmountText(text);
        }));
        binding.inputNote.addTextChangedListener(new SimpleWatcher(text -> {
            if (!rendering) viewModel.setNote(text);
        }));
        binding.buttonSave.setOnClickListener(v -> viewModel.save());

        viewModel.isEditing().observe(getViewLifecycleOwner(), editing -> {
            binding.toolbar.setTitle(editing ? R.string.transaction_editor_edit_title : R.string.transaction_editor_new_title);
            binding.toolbar.getMenu().findItem(R.id.action_delete).setVisible(editing);
        });
        viewModel.getCategories().observe(getViewLifecycleOwner(), categories -> {
            viewModel.onCategoriesLoaded(categories);
            if (lastForm != null) render(lastForm);
        });
        viewModel.getForm().observe(getViewLifecycleOwner(), this::render);
        viewModel.getErrors().observe(getViewLifecycleOwner(), this::renderErrors);
        viewModel.getCloseEvents().observe(getViewLifecycleOwner(), event -> {
            if (event.getContentIfNotHandled() != null) close();
        });
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            Integer message = event.getContentIfNotHandled();
            if (message != null) Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
        });
    }

    private void render(@NonNull TransactionForm form) {
        lastForm = form;
        rendering = true;
        ChipUtils.check(binding.groupType, form.type);
        setTextIfChanged(binding.inputAmount, form.amountText);
        setTextIfChanged(binding.inputNote, form.note);
        rebuildCategoryChips(form);
        rebuildAccountChips(form);
        ChipUtils.check(binding.groupCategory, form.categoryId);
        renderDate(form);
        rendering = false;
    }

    private void rebuildAccountChips(@NonNull TransactionForm form) {
        if (shownAccounts == null) return;
        boolean several = shownAccounts.size() > 1;
        binding.labelAccount.setVisibility(several ? View.VISIBLE : View.GONE);
        binding.groupAccount.setVisibility(several ? View.VISIBLE : View.GONE);
        List<Long> ids = new java.util.ArrayList<>();
        for (com.nexora.app.feature.finance.data.AccountEntity a : shownAccounts) ids.add(a.id);
        if (!ids.equals(shownAccountIds)) {
            shownAccountIds = ids;
            binding.groupAccount.removeAllViews();
            LayoutInflater inflater = getLayoutInflater();
            for (com.nexora.app.feature.finance.data.AccountEntity a : shownAccounts) {
                ChipUtils.add(binding.groupAccount, inflater, a.name, a.id);
            }
        }
        boolean before = rendering;
        rendering = true;
        ChipUtils.check(binding.groupAccount, form.accountId);
        rendering = before;
    }

    private void rebuildCategoryChips(@NonNull TransactionForm form) {
        List<FinanceCategoryEntity> options = viewModel.categoriesOfType(form.type);
        if (form.type == shownCategoryType && options.equals(shownCategories)) {
            return;
        }
        shownCategoryType = form.type;
        shownCategories = options;
        binding.groupCategory.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        for (FinanceCategoryEntity category : options) {
            ChipUtils.add(binding.groupCategory, inflater, category.name, category.id);
        }
    }

    private void renderDate(@NonNull TransactionForm form) {
        LocalDate today = viewModel.today();
        long day = form.date;
        DateChoice choice = day == today.toEpochDay() ? DateChoice.TODAY
                : day == today.toEpochDay() - 1 ? DateChoice.YESTERDAY : DateChoice.PICK;
        for (int i = 0; i < binding.groupDate.getChildCount(); i++) {
            Chip chip = (Chip) binding.groupDate.getChildAt(i);
            if (chip.getTag() == DateChoice.PICK) {
                chip.setText(choice == DateChoice.PICK
                        ? DateFormats.fullDate(requireContext(), LocalDate.ofEpochDay(day), today)
                        : getString(R.string.due_pick));
            }
        }
        ChipUtils.check(binding.groupDate, choice);
    }

    private void renderErrors(@NonNull TransactionValidationResult errors) {
        binding.layoutAmount.setError(errors.amount == null ? null : getString(FinanceUi.amountError(errors.amount)));
        binding.layoutNote.setError(errors.note == null ? null : getString(R.string.error_note_too_long));
        showError(binding.categoryError, errors.category == null ? 0
                : errors.category == TransactionValidationResult.CategoryError.REQUIRED
                ? R.string.error_category_required : R.string.error_category_wrong_type);
        showError(binding.dateError, errors.date == null ? 0 : R.string.error_date_future);
        if (errors.amount != null) binding.inputAmount.requestFocus();
    }

    private void showError(android.widget.TextView view, int message) {
        view.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
        if (message != 0) view.setText(message);
    }

    private void showDatePicker() {
        LocalDate base = lastForm == null ? viewModel.today() : LocalDate.ofEpochDay(lastForm.date);
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.field_date)
                .setSelection(base.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
                .build();
        picker.addOnPositiveButtonClickListener(selection -> viewModel.setDate(
                (int) Instant.ofEpochMilli(selection).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()));
        picker.addOnDismissListener(dialog -> {
            if (binding != null && lastForm != null) render(lastForm);
        });
        picker.show(getChildFragmentManager(), "transaction_date");
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.transaction_delete_title)
                .setMessage(R.string.transaction_delete_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> viewModel.delete())
                .show();
    }

    private void close() {
        NavHostFragment.findNavController(this).navigateUp();
    }

    private static void setTextIfChanged(TextInputEditText edit, String text) {
        Editable current = edit.getText();
        if (current == null || !current.toString().equals(text)) {
            edit.setText(text);
            edit.setSelection(text.length());
        }
    }

    @Override
    public void onDestroyView() {
        binding = null;
        shownCategories = null;
        shownCategoryType = null;
        super.onDestroyView();
    }

    /** Text watcher that reports only the new text. */
    static final class SimpleWatcher implements TextWatcher {
        private final java.util.function.Consumer<String> onChanged;

        SimpleWatcher(java.util.function.Consumer<String> onChanged) {
            this.onChanged = onChanged;
        }

        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }

        @Override
        public void afterTextChanged(Editable s) {
            onChanged.accept(s.toString());
        }
    }
}
