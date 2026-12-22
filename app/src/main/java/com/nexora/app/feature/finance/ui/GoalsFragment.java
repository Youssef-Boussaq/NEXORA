package com.nexora.app.feature.finance.ui;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.nexora.app.R;
import com.nexora.app.core.money.CurrencyCode;
import com.nexora.app.core.money.Money;
import com.nexora.app.databinding.DialogGoalAmountBinding;
import com.nexora.app.databinding.DialogGoalBinding;
import com.nexora.app.feature.finance.data.SavingsGoalEntity;
import com.nexora.app.feature.finance.domain.GoalProgress;

import java.util.ArrayList;
import java.util.List;

/** Savings goals: a progress ring each, put money aside or take it back, edit or delete. */
public class GoalsFragment extends FinanceListFragment {

    private List<SavingsGoalEntity> goals = new ArrayList<>();
    /** The date being chosen in the open dialog (epoch day), or null. */
    @Nullable private Integer dialogDate;

    @Override protected int titleRes() { return R.string.goals_title; }
    @Override protected int addRes() { return R.string.goals_add; }
    @Override protected int emptyTitleRes() { return R.string.goals_empty_title; }
    @Override protected int emptyMessageRes() { return R.string.goals_empty_message; }

    @Override
    protected void observe() {
        viewModel.getGoals().observe(getViewLifecycleOwner(), list -> {
            goals = list;
            List<FinanceRowAdapter.Row> rows = new ArrayList<>();
            for (SavingsGoalEntity g : list) {
                GoalProgress p = GoalProgress.of(g, viewModel.today());
                StringBuilder sub = new StringBuilder();
                sub.append(getString(R.string.goal_saved_of, FinanceUi.plain(g.savedMinor), FinanceUi.money(g.targetMinor))).append("\n");
                sub.append(p.reached ? getString(R.string.goal_reached)
                        : getString(R.string.goal_remaining, FinanceUi.money(p.remainingMinor)));
                if (p.daysLeft != null) {
                    sub.append(" · ").append(p.daysLeft < 0 ? getString(R.string.goal_date_passed)
                            : getResources().getQuantityString(R.plurals.goal_days_left, p.daysLeft, p.daysLeft));
                }
                if (p.monthlyNeededMinor != null) {
                    sub.append("\n").append(getString(R.string.goal_monthly, FinanceUi.money(p.monthlyNeededMinor)));
                }
                rows.add(new FinanceRowAdapter.Row(0, g.id, g.name, sub.toString(), "", p.percent, 0, 0));
            }
            show(rows, null);
        });
    }

    @Override
    protected void onAddClicked() {
        showGoalDialog(null);
    }

    @Override
    public void onRowClicked(@NonNull FinanceRowAdapter.Row row) {
        for (SavingsGoalEntity g : goals) {
            if (g.id != row.id) continue;
            CharSequence[] options = {getString(R.string.goal_add_money), getString(R.string.goal_take_money), getString(R.string.goal_editor_edit)};
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(g.name)
                    .setItems(options, (d, which) -> {
                        if (which == 0) showAmountDialog(g, true);
                        else if (which == 1) showAmountDialog(g, false);
                        else showGoalDialog(g);
                    })
                    .show();
            return;
        }
    }

    private void showAmountDialog(@NonNull SavingsGoalEntity goal, boolean add) {
        DialogGoalAmountBinding d = DialogGoalAmountBinding.inflate(getLayoutInflater());
        d.goalAdjustInfo.setText(getString(R.string.goal_adjust_message, FinanceUi.money(goal.savedMinor)));
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(add ? R.string.goal_add_money : R.string.goal_take_money)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();
        dialog.setOnShowListener(x -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    Integer error = viewModel.adjustGoal(goal.id, String.valueOf(d.inputGoalAmount.getText()), add);
                    if (error == null) dialog.dismiss();
                    else d.layoutGoalAmount.setError(getString(error));
                }));
        dialog.show();
    }

    private void showGoalDialog(@Nullable SavingsGoalEntity existing) {
        DialogGoalBinding d = DialogGoalBinding.inflate(getLayoutInflater());
        dialogDate = existing == null ? null : existing.targetDate;
        if (existing != null) {
            d.inputGoalName.setText(existing.name);
            d.inputGoalTarget.setText(Money.ofMinor(existing.targetMinor, CurrencyCode.DEFAULT)
                    .toBigDecimal().toPlainString());
        }
        Runnable refresh = () -> {
            d.buttonGoalDate.setText(dialogDate == null ? getString(R.string.goal_date_none) : dateText(dialogDate));
            d.buttonGoalDateClear.setVisibility(dialogDate == null ? View.GONE : View.VISIBLE);
        };
        refresh.run();
        d.buttonGoalDate.setOnClickListener(v -> pickDate(dialogDate, day -> {
            dialogDate = day;
            refresh.run();
        }));
        d.buttonGoalDateClear.setOnClickListener(v -> {
            dialogDate = null;
            refresh.run();
        });
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? R.string.goal_editor_new : R.string.goal_editor_edit)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null);
        if (existing != null) {
            builder.setNeutralButton(R.string.action_delete, (dlg, w) ->
                    confirmDelete(R.string.goal_delete_title, R.string.goal_delete_message,
                            () -> viewModel.deleteGoal(existing.id)));
        }
        androidx.appcompat.app.AlertDialog dialog = builder.create();
        dialog.setOnShowListener(x -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    Integer error = viewModel.saveGoal(existing == null ? 0L : existing.id,
                            String.valueOf(d.inputGoalName.getText()),
                            String.valueOf(d.inputGoalTarget.getText()), dialogDate);
                    if (error == null) dialog.dismiss();
                    else if (error == R.string.goal_invalid) d.layoutGoalName.setError(getString(error));
                    else d.layoutGoalTarget.setError(getString(error));
                }));
        dialog.show();
    }
}
