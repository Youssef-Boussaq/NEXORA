package com.nexora.app.feature.finance.ui;

import android.view.MenuItem;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.nexora.app.R;
import com.nexora.app.core.money.CurrencyCode;
import com.nexora.app.core.money.Money;
import com.nexora.app.core.ui.ChipUtils;
import com.nexora.app.databinding.DialogAccountBinding;
import com.nexora.app.databinding.DialogTransferBinding;
import com.nexora.app.feature.finance.data.AccountEntity;
import com.nexora.app.feature.finance.data.TransferEntity;
import com.nexora.app.feature.finance.domain.AccountBalance;
import com.nexora.app.feature.finance.domain.AccountType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Accounts with their balances and the total, the recent transfers, and the transfer and account dialogs. */
public class AccountsFragment extends FinanceListFragment {

    private static final int KIND_ACCOUNT = 0;
    private static final int KIND_TRANSFER = 1;
    private static final int MENU_TRANSFER = 1;

    private List<AccountBalance> balances = new ArrayList<>();
    private List<TransferEntity> transfers = new ArrayList<>();

    @Override protected int titleRes() { return R.string.accounts_title; }
    @Override protected int addRes() { return R.string.accounts_add; }
    @Override protected int emptyTitleRes() { return R.string.accounts_title; }
    @Override protected int emptyMessageRes() { return R.string.transfer_needs_two; }

    @Override
    protected void setupToolbar() {
        binding.toolbar.getMenu().add(0, MENU_TRANSFER, 0, R.string.transfer_action)
                .setIcon(R.drawable.ic_trending_up)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
    }

    @Override
    protected void onToolbarMenu(@NonNull MenuItem item) {
        if (item.getItemId() == MENU_TRANSFER) showTransferDialog();
    }

    @Override
    protected void observe() {
        viewModel.getBalances().observe(getViewLifecycleOwner(), list -> {
            balances = list;
            render();
        });
        viewModel.getTransfers().observe(getViewLifecycleOwner(), list -> {
            transfers = list;
            render();
        });
    }

    private void render() {
        if (binding == null) return;
        Map<Long, String> names = new HashMap<>();
        List<FinanceRowAdapter.Row> rows = new ArrayList<>();
        for (AccountBalance b : balances) {
            names.put(b.account.id, b.account.name);
            String type = getString(FinanceUi.accountTypeLabel(b.account.type));
            rows.add(new FinanceRowAdapter.Row(KIND_ACCOUNT, b.account.id, b.account.name,
                    b.account.isDefault ? type + " · " + getString(R.string.account_main_badge) : type,
                    FinanceUi.money(b.balanceMinor), -1, R.drawable.ic_wallet, 0));
        }
        int shown = 0;
        for (TransferEntity t : transfers) {
            if (shown++ >= 10) break;
            String title = getString(R.string.transfer_row, name(names, t.fromAccountId), name(names, t.toAccountId));
            String subtitle = dateText(t.date) + (t.note.isEmpty() ? "" : " · " + t.note);
            rows.add(new FinanceRowAdapter.Row(KIND_TRANSFER, t.id, title, subtitle, FinanceUi.money(t.amountMinor),
                    -1, R.drawable.ic_trending_up, 0));
        }
        show(rows, balances.isEmpty() ? null : getString(R.string.accounts_total) + ": "
                + FinanceUi.money(AccountBalance.total(balances)));
    }

    private static String name(Map<Long, String> names, long id) {
        String n = names.get(id);
        return n == null ? "?" : n;
    }

    @Override
    protected void onAddClicked() {
        showAccountDialog(null);
    }

    @Override
    public void onRowClicked(@NonNull FinanceRowAdapter.Row row) {
        if (row.kind == KIND_TRANSFER) {
            confirmDelete(R.string.transfer_delete_title, R.string.transfer_delete_message,
                    () -> viewModel.deleteTransfer(row.id));
            return;
        }
        for (AccountBalance b : balances) {
            if (b.account.id == row.id) {
                showAccountDialog(b.account);
                return;
            }
        }
    }

    private void showAccountDialog(@Nullable AccountEntity existing) {
        DialogAccountBinding d = DialogAccountBinding.inflate(getLayoutInflater());
        for (AccountType type : AccountType.values()) {
            ChipUtils.add(d.groupAccountType, getLayoutInflater(), getString(FinanceUi.accountTypeLabel(type)), type);
        }
        AccountType type = existing == null ? AccountType.BANK : existing.type;
        ChipUtils.check(d.groupAccountType, type);
        boolean main = existing != null && existing.isDefault;
        if (existing != null) {
            d.inputAccountName.setText(existing.name);
            if (existing.openingBalanceMinor != 0 && !main) {
                d.inputAccountOpening.setText(Money.ofMinor(existing.openingBalanceMinor, CurrencyCode.DEFAULT)
                        .toBigDecimal().toPlainString());
            }
        }
        d.layoutAccountOpening.setVisibility(main ? View.GONE : View.VISIBLE);
        d.accountMainHelp.setVisibility(main ? View.VISIBLE : View.GONE);
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? R.string.account_editor_new : R.string.account_editor_edit)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null);
        if (existing != null && !main) {
            builder.setNeutralButton(R.string.action_delete, (dlg, w) -> viewModel.deleteAccount(existing.id));
        }
        androidx.appcompat.app.AlertDialog dialog = builder.create();
        dialog.setOnShowListener(x -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    Object chosen = ChipUtils.checkedTag(d.groupAccountType);
                    Integer error = viewModel.saveAccount(existing == null ? 0L : existing.id,
                            String.valueOf(d.inputAccountName.getText()),
                            chosen instanceof AccountType ? (AccountType) chosen : AccountType.CASH,
                            String.valueOf(d.inputAccountOpening.getText()));
                    if (error == null) {
                        dialog.dismiss();
                    } else if (error == R.string.account_invalid) {
                        d.layoutAccountName.setError(getString(error));
                    } else {
                        d.layoutAccountOpening.setError(getString(error));
                    }
                }));
        dialog.show();
    }

    private void showTransferDialog() {
        if (balances.size() < 2) {
            android.widget.Toast.makeText(requireContext(), R.string.transfer_needs_two, android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        DialogTransferBinding d = DialogTransferBinding.inflate(getLayoutInflater());
        for (AccountBalance b : balances) {
            ChipUtils.add(d.groupFrom, getLayoutInflater(), b.account.name, b.account.id);
            ChipUtils.add(d.groupTo, getLayoutInflater(), b.account.name, b.account.id);
        }
        ChipUtils.check(d.groupFrom, balances.get(0).account.id);
        ChipUtils.check(d.groupTo, balances.get(1).account.id);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.transfer_title)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();
        dialog.setOnShowListener(x -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    Object from = ChipUtils.checkedTag(d.groupFrom);
                    Object to = ChipUtils.checkedTag(d.groupTo);
                    Integer error = viewModel.saveTransfer(from instanceof Long ? (Long) from : 0L,
                            to instanceof Long ? (Long) to : 0L,
                            String.valueOf(d.inputTransferAmount.getText()),
                            String.valueOf(d.inputTransferNote.getText()));
                    if (error == null) {
                        dialog.dismiss();
                    } else {
                        d.layoutTransferAmount.setError(getString(error));
                    }
                }));
        dialog.show();
    }
}
