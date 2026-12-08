package com.nexora.app.feature.finance.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.nexora.app.R;
import com.nexora.app.databinding.ItemBudgetBinding;
import com.nexora.app.feature.finance.data.BudgetEntity;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.domain.BudgetEvaluator;
import com.nexora.app.feature.finance.domain.FinanceCalculator;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/** One card per budget: progress bar, spent of limit, and what is left (or over). */
public final class BudgetAdapter extends ListAdapter<FinanceCalculator.BudgetRow, BudgetAdapter.Holder> {

    public interface Listener {
        void onBudgetClicked(long budgetId);
    }

    private final Listener listener;
    private Map<Long, FinanceCategoryEntity> categories = Collections.emptyMap();

    public BudgetAdapter(@NonNull Listener listener) {
        super(new DiffUtil.ItemCallback<FinanceCalculator.BudgetRow>() {
            @Override
            public boolean areItemsTheSame(@NonNull FinanceCalculator.BudgetRow a, @NonNull FinanceCalculator.BudgetRow b) {
                return a.budget.id == b.budget.id;
            }

            @Override
            public boolean areContentsTheSame(@NonNull FinanceCalculator.BudgetRow a, @NonNull FinanceCalculator.BudgetRow b) {
                return a.spentMinor == b.spentMinor && a.budget.limitMinor == b.budget.limitMinor
                        && a.budget.categoryId == b.budget.categoryId;
            }
        });
        this.listener = listener;
    }

    public void submit(@NonNull List<FinanceCalculator.BudgetRow> rows, @NonNull Map<Long, FinanceCategoryEntity> categories) {
        boolean changed = !categories.equals(this.categories);
        this.categories = categories;
        submitList(rows);
        if (changed) {
            notifyDataSetChanged();
        }
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemBudgetBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        FinanceCalculator.BudgetRow row = getItem(position);
        Context context = holder.itemView.getContext();
        ItemBudgetBinding b = holder.binding;

        String name;
        if (row.budget.categoryId == BudgetEntity.OVERALL) {
            name = context.getString(R.string.budget_overall);
        } else {
            FinanceCategoryEntity c = categories.get(row.budget.categoryId);
            name = c == null ? "" : c.name;
        }
        int level = row.level();
        @ColorRes int colorRes = level == BudgetEvaluator.LEVEL_EXCEEDED ? R.color.nx_expense
                : level == BudgetEvaluator.LEVEL_WARNING ? R.color.nx_warning : R.color.nx_income;
        int color = context.getColor(colorRes);

        b.budgetName.setText(name);
        b.budgetPercent.setText(context.getString(R.string.budget_percent, row.percentUsed()));
        b.budgetPercent.setTextColor(color);
        b.budgetProgress.setProgress(row.progress());
        b.budgetProgress.setIndicatorColor(color);
        b.budgetSpent.setText(context.getString(R.string.budget_spent_of,
                FinanceUi.money(row.spentMinor), FinanceUi.money(row.budget.limitMinor)));
        long remaining = row.remainingMinor();
        b.budgetRemaining.setText(remaining >= 0
                ? context.getString(R.string.budget_remaining, FinanceUi.money(remaining))
                : context.getString(R.string.budget_over_by, FinanceUi.money(-remaining)));
        b.budgetRemaining.setTextColor(color);

        long id = row.budget.id;
        holder.itemView.setOnClickListener(v -> listener.onBudgetClicked(id));
        holder.itemView.setContentDescription(name + ", " + b.budgetSpent.getText() + ", " + b.budgetRemaining.getText());
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemBudgetBinding binding;

        Holder(@NonNull ItemBudgetBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
