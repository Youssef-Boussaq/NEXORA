package com.nexora.app.feature.finance.ui;

import android.content.res.ColorStateList;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.nexora.app.R;
import com.nexora.app.core.ui.ChipUtils;
import com.nexora.app.databinding.DialogCategoryBinding;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.domain.TransactionType;

import java.util.ArrayList;
import java.util.List;

/** All categories with their icon and colour; add your own, restyle any, delete the ones you added and no longer use. */
public class CategoriesFragment extends FinanceListFragment {

    private List<FinanceCategoryEntity> categories = new ArrayList<>();

    @Override protected int titleRes() { return R.string.categories_title; }
    @Override protected int addRes() { return R.string.categories_add; }
    @Override protected int emptyTitleRes() { return R.string.categories_title; }
    @Override protected int emptyMessageRes() { return R.string.categories_add; }

    @Override
    protected void observe() {
        viewModel.getCategories().observe(getViewLifecycleOwner(), list -> {
            categories = list;
            List<FinanceRowAdapter.Row> rows = new ArrayList<>();
            for (FinanceCategoryEntity c : list) {
                String type = getString(FinanceUi.typeLabel(c.type));
                rows.add(new FinanceRowAdapter.Row(0, c.id, c.name,
                        c.isDefault ? type + " · " + getString(R.string.category_builtin) : type, "", -1,
                        FinanceUi.categoryIcon(c.iconKey), FinanceUi.categoryColor(requireContext(), c.colorKey)));
            }
            show(rows, null);
        });
    }

    @Override
    protected void onAddClicked() {
        showDialog(null);
    }

    @Override
    public void onRowClicked(@NonNull FinanceRowAdapter.Row row) {
        for (FinanceCategoryEntity c : categories) {
            if (c.id == row.id) {
                showDialog(c);
                return;
            }
        }
    }

    private void showDialog(@Nullable FinanceCategoryEntity existing) {
        DialogCategoryBinding d = DialogCategoryBinding.inflate(getLayoutInflater());
        android.view.LayoutInflater inflater = getLayoutInflater();
        ChipUtils.add(d.groupCategoryType, inflater, getString(R.string.transaction_type_expense), TransactionType.EXPENSE);
        ChipUtils.add(d.groupCategoryType, inflater, getString(R.string.transaction_type_income), TransactionType.INCOME);
        ChipUtils.check(d.groupCategoryType, existing == null ? TransactionType.EXPENSE : existing.type);
        boolean editing = existing != null;
        d.labelCategoryType.setVisibility(editing ? View.GONE : View.VISIBLE); // the type of a category never changes
        d.groupCategoryType.setVisibility(editing ? View.GONE : View.VISIBLE);
        for (String key : FinanceUi.COLOR_KEYS) {
            Chip chip = ChipUtils.add(d.groupCategoryColor, inflater, getString(FinanceUi.colorName(key)), key);
            chip.setChipIconResource(R.drawable.ic_widget_circle);
            chip.setChipIconTint(ColorStateList.valueOf(requireContext().getColor(FinanceUi.categoryColorRes(key))));
            chip.setChipIconVisible(true);
        }
        for (String key : FinanceUi.ICON_KEYS) {
            Chip chip = ChipUtils.add(d.groupCategoryIcon, inflater, "", key);
            chip.setChipIconResource(FinanceUi.categoryIcon(key));
            chip.setChipIconVisible(true);
            chip.setContentDescription(key.replace('_', ' '));
        }
        ChipUtils.check(d.groupCategoryColor, existing != null && FinanceUi.categoryColorRes(existing.colorKey) != 0
                ? existing.colorKey : "indigo");
        ChipUtils.check(d.groupCategoryIcon, existing != null && java.util.Arrays.asList(FinanceUi.ICON_KEYS).contains(existing.iconKey)
                ? existing.iconKey : "wallet");
        if (existing != null) d.inputCategoryName.setText(existing.name);
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(editing ? R.string.category_editor_edit : R.string.category_editor_new)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null);
        if (existing != null && !existing.isDefault) {
            builder.setNeutralButton(R.string.action_delete, (dlg, w) -> viewModel.deleteCategory(existing.id));
        }
        androidx.appcompat.app.AlertDialog dialog = builder.create();
        dialog.setOnShowListener(x -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    Object type = ChipUtils.checkedTag(d.groupCategoryType);
                    Object color = ChipUtils.checkedTag(d.groupCategoryColor);
                    Object icon = ChipUtils.checkedTag(d.groupCategoryIcon);
                    Integer error = viewModel.saveCategory(existing == null ? 0L : existing.id,
                            String.valueOf(d.inputCategoryName.getText()),
                            editing ? existing.type : type instanceof TransactionType ? (TransactionType) type : TransactionType.EXPENSE,
                            icon instanceof String ? (String) icon : "wallet",
                            color instanceof String ? (String) color : "indigo");
                    if (error == null) dialog.dismiss();
                    else d.layoutCategoryName.setError(getString(error));
                }));
        dialog.show();
    }
}
