package com.nexora.app.feature.finance.ui;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.nexora.app.R;
import com.nexora.app.core.money.CurrencyCode;
import com.nexora.app.core.money.Money;
import com.nexora.app.core.ui.ChipUtils;
import com.nexora.app.databinding.DialogRecurringBinding;
import com.nexora.app.feature.finance.data.AccountEntity;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.data.RecurringEntity;
import com.nexora.app.feature.finance.domain.TransactionType;
import com.nexora.app.feature.tasks.domain.RecurrenceType;

import java.util.ArrayList;
import java.util.List;

/** Salary, rent, subscriptions: repeating transactions that are added on their date, with a reminder before. */
public class RecurringFragment extends FinanceListFragment {

    private List<RecurringEntity> items = new ArrayList<>();
    private List<FinanceCategoryEntity> categories = new ArrayList<>();
    private List<AccountEntity> accounts = new ArrayList<>();
    private int dialogDate;

    @Override protected int titleRes() { return R.string.recurring_title; }
    @Override protected int addRes() { return R.string.recurring_add; }
    @Override protected int emptyTitleRes() { return R.string.recurring_empty_title; }
    @Override protected int emptyMessageRes() { return R.string.recurring_empty_message; }

    @Override
    protected void observe() {
        viewModel.getCategories().observe(getViewLifecycleOwner(), list -> categories = list);
        viewModel.getAccounts().observe(getViewLifecycleOwner(), list -> accounts = list);
        viewModel.getRecurring().observe(getViewLifecycleOwner(), list -> {
            items = list;
            List<FinanceRowAdapter.Row> rows = new ArrayList<>();
            for (RecurringEntity r : list) {
                String name = !r.note.isEmpty() ? r.note : categoryName(r.categoryId);
                String sub = r.isActive ? getString(R.string.recurring_next, dateText(r.nextDate))
                        : getString(R.string.recurring_paused);
                rows.add(new FinanceRowAdapter.Row(0, r.id, name, sub + " · " + getString(repeatLabel(r.recurrenceType)),
                        FinanceUi.transactionAmount(r.type, r.amountMinor), -1, R.drawable.ic_schedule, 0));
            }
            show(rows, getString(R.string.recurring_help));
        });
    }

    private String categoryName(long id) {
        for (FinanceCategoryEntity c : categories) if (c.id == id) return c.name;
        return "";
    }

    private static int repeatLabel(@NonNull RecurrenceType type) {
        switch (type) {
            case DAILY: return R.string.repeat_daily;
            case WEEKLY: return R.string.repeat_weekly;
            default: return R.string.repeat_monthly;
        }
    }

    @Override
    protected void onAddClicked() {
        showDialog(null);
    }

    @Override
    public void onRowClicked(@NonNull FinanceRowAdapter.Row row) {
        for (RecurringEntity r : items) {
            if (r.id != row.id) continue;
            CharSequence[] options = {getString(R.string.recurring_editor_edit),
                    getString(r.isActive ? R.string.recurring_pause : R.string.recurring_resume),
                    getString(R.string.action_delete)};
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(row.title)
                    .setItems(options, (dlg, which) -> {
                        if (which == 0) showDialog(r);
                        else if (which == 1) viewModel.setRecurringActive(r.id, !r.isActive);
                        else confirmDelete(R.string.recurring_delete_title, R.string.recurring_delete_message,
                                () -> viewModel.deleteRecurring(r.id));
                    })
                    .show();
            return;
        }
    }

    private void showDialog(@Nullable RecurringEntity existing) {
        DialogRecurringBinding d = DialogRecurringBinding.inflate(getLayoutInflater());
        android.view.LayoutInflater inflater = getLayoutInflater();
        TransactionType[] type = {existing == null ? TransactionType.EXPENSE : existing.type};
        ChipUtils.add(d.groupRecurringType, inflater, getString(R.string.transaction_type_expense), TransactionType.EXPENSE);
        ChipUtils.add(d.groupRecurringType, inflater, getString(R.string.transaction_type_income), TransactionType.INCOME);
        ChipUtils.check(d.groupRecurringType, type[0]);
        for (AccountEntity a : accounts) ChipUtils.add(d.groupRecurringAccount, inflater, a.name, a.id);
        ChipUtils.check(d.groupRecurringAccount, existing == null ? AccountEntity.DEFAULT_ID : existing.accountId);
        d.labelRecurringAccount.setVisibility(accounts.size() > 1 ? View.VISIBLE : View.GONE);
        d.groupRecurringAccount.setVisibility(accounts.size() > 1 ? View.VISIBLE : View.GONE);
        RecurrenceType[] repeats = {RecurrenceType.WEEKLY, RecurrenceType.MONTHLY, RecurrenceType.DAILY};
        for (RecurrenceType r : repeats) ChipUtils.add(d.groupRecurringRepeat, inflater, getString(repeatLabel(r)), r);
        ChipUtils.check(d.groupRecurringRepeat, existing == null ? RecurrenceType.MONTHLY : existing.recurrenceType);
        int[] reminds = {0, 1, 3, 7};
        int[] remindLabels = {R.string.remind_none, R.string.remind_1, R.string.remind_3, R.string.remind_7};
        for (int i = 0; i < reminds.length; i++) ChipUtils.add(d.groupRecurringRemind, inflater, getString(remindLabels[i]), reminds[i]);
        ChipUtils.check(d.groupRecurringRemind, existing == null ? 3 : existing.remindDaysBefore);
        dialogDate = existing == null ? (int) viewModel.today().toEpochDay() : existing.nextDate;
        d.buttonRecurringDate.setText(dateText(dialogDate));
        d.buttonRecurringDate.setOnClickListener(v -> pickDate(dialogDate, day -> {
            dialogDate = day;
            d.buttonRecurringDate.setText(dateText(day));
        }));
        if (existing != null) {
            d.inputRecurringAmount.setText(Money.ofMinor(existing.amountMinor, CurrencyCode.DEFAULT).toBigDecimal().toPlainString());
            d.inputRecurringNote.setText(existing.note);
        }
        Runnable rebuildCategories = () -> {
            Object keep = ChipUtils.checkedTag(d.groupRecurringCategory);
            d.groupRecurringCategory.removeAllViews();
            for (FinanceCategoryEntity c : categories) {
                if (c.type == type[0]) ChipUtils.add(d.groupRecurringCategory, inflater, c.name, c.id);
            }
            ChipUtils.check(d.groupRecurringCategory, keep != null ? keep : existing == null ? null : existing.categoryId);
        };
        rebuildCategories.run();
        d.groupRecurringType.setOnCheckedStateChangeListener((g, ids) -> {
            Object t = ChipUtils.checkedTag(g);
            if (t instanceof TransactionType && t != type[0]) {
                type[0] = (TransactionType) t;
                d.groupRecurringCategory.removeAllViews();
                rebuildCategories.run();
            }
        });
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? R.string.recurring_editor_new : R.string.recurring_editor_edit)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null);
        androidx.appcompat.app.AlertDialog dialog = builder.create();
        dialog.setOnShowListener(x -> {
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                Object category = ChipUtils.checkedTag(d.groupRecurringCategory);
                Object account = ChipUtils.checkedTag(d.groupRecurringAccount);
                Object repeat = ChipUtils.checkedTag(d.groupRecurringRepeat);
                Object remind = ChipUtils.checkedTag(d.groupRecurringRemind);
                Integer error = viewModel.saveRecurring(existing == null ? 0L : existing.id, type[0],
                        String.valueOf(d.inputRecurringAmount.getText()),
                        category instanceof Long ? (Long) category : 0L,
                        account instanceof Long ? (Long) account : AccountEntity.DEFAULT_ID,
                        String.valueOf(d.inputRecurringNote.getText()),
                        repeat instanceof RecurrenceType ? (RecurrenceType) repeat : RecurrenceType.MONTHLY, 1,
                        dialogDate, remind instanceof Integer ? (Integer) remind : 0,
                        existing == null || existing.isActive);
                if (error == null) dialog.dismiss();
                else d.layoutRecurringAmount.setError(getString(error));
            });
        });
        dialog.show();
    }
}
