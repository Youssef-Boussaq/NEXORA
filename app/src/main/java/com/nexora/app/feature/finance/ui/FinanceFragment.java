package com.nexora.app.feature.finance.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.core.money.CurrencyCode;
import com.nexora.app.core.money.Money;
import com.nexora.app.databinding.DialogOpeningBalanceBinding;
import com.nexora.app.databinding.FragmentFinanceBinding;
import com.nexora.app.databinding.ItemCategoryTotalBinding;
import com.nexora.app.di.ViewModelFactory;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.domain.AmountError;
import com.nexora.app.feature.finance.domain.FinanceCalculator;
import com.nexora.app.feature.finance.domain.MonthKey;
import com.nexora.app.feature.finance.domain.TransactionFilter;
import com.nexora.app.feature.finance.domain.TransactionType;

import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The Finance tab: balance and month totals on top, then Transactions, Budgets and Reports. */
public class FinanceFragment extends Fragment
        implements TransactionAdapter.Listener, BudgetAdapter.Listener {

    private static final String KEY_TAB = "tab";

    private FragmentFinanceBinding binding;
    private FinanceViewModel viewModel;
    private TransactionAdapter transactionAdapter;
    private BudgetAdapter budgetAdapter;
    private int tab = R.id.tab_transactions;
    private FinanceViewModel.State lastState;


    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentFinanceBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (savedInstanceState != null) {
            tab = savedInstanceState.getInt(KEY_TAB, R.id.tab_transactions);
        }
        viewModel = new ViewModelProvider(this, new ViewModelFactory(NexoraApp.container(requireContext())))
                .get(FinanceViewModel.class);

        transactionAdapter = new TransactionAdapter(this);
        binding.transactionList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.transactionList.setAdapter(transactionAdapter);
        binding.transactionList.setItemAnimator(null);
        budgetAdapter = new BudgetAdapter(this);
        binding.budgetList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.budgetList.setAdapter(budgetAdapter);
        binding.budgetList.setItemAnimator(null);

        binding.toolbar.inflateMenu(R.menu.finance_toolbar);
        binding.toolbar.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_opening_balance) {
                showOpeningBalanceDialog();
            } else if (id == R.id.action_search) {
                showFilterDialog();
            } else if (id == R.id.action_accounts) {
                NavHostFragment.findNavController(this).navigate(R.id.accountsFragment);
            } else if (id == R.id.action_goals) {
                NavHostFragment.findNavController(this).navigate(R.id.goalsFragment);
            } else if (id == R.id.action_recurring) {
                NavHostFragment.findNavController(this).navigate(R.id.recurringFragment);
            } else if (id == R.id.action_categories) {
                NavHostFragment.findNavController(this).navigate(R.id.categoriesFragment);
            } else {
                return false;
            }
            return true;
        });
        binding.tileIncome.setCompact();
        binding.tileExpenses.setCompact();
        binding.tileSavings.setCompact();

        binding.monthPrevious.setOnClickListener(v -> viewModel.showPreviousMonth());
        binding.monthNext.setOnClickListener(v -> viewModel.showNextMonth());
        binding.tabs.check(tab);
        binding.tabs.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                tab = checkedId;
                if (lastState != null) render(lastState);
            }
        });
        binding.fabAdd.setOnClickListener(v -> {
            if (tab == R.id.tab_budgets) {
                openBudgetEditor(0L);
            } else {
                openTransactionEditor(0L);
            }
        });

        viewModel.getState().observe(getViewLifecycleOwner(), state -> {
            lastState = state;
            render(state);
        });
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            Integer message = event.getContentIfNotHandled();
            if (message != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT)
                        .setAnchorView(binding.fabAdd).show();
            }
        });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_TAB, tab);
    }

    private void render(@NonNull FinanceViewModel.State state) {
        binding.balanceValue.setAmount(state.balanceMinor);
        binding.balanceValue.setContentDescription(getString(R.string.finance_balance) + " "
                + FinanceUi.money(state.balanceMinor));
        binding.monthLabel.setText(monthTitle(state));
        binding.monthNext.setEnabled(state.canGoNext);
        binding.monthNext.setAlpha(state.canGoNext ? 1f : 0.38f);

        FinanceCalculator.PeriodSummary m = state.monthSummary;
        binding.tileIncome.set(getString(R.string.finance_income), FinanceUi.plain(m.incomeMinor), FinanceUi.money(m.incomeMinor));
        binding.tileExpenses.set(getString(R.string.finance_expenses), FinanceUi.plain(m.expensesMinor), FinanceUi.money(m.expensesMinor));
        binding.tileSavings.set(getString(R.string.finance_savings), FinanceUi.signedPlain(m.netMinor()), FinanceUi.signedMoney(m.netMinor()));
        binding.tileIncome.setValueColor(requireContext().getColor(R.color.nx_income));
        binding.tileExpenses.setValueColor(requireContext().getColor(R.color.nx_expense));
        binding.todayWeek.setText(getString(R.string.finance_today_week,
                FinanceUi.money(state.todaySummary.expensesMinor), FinanceUi.money(state.weekSummary.expensesMinor)));

        boolean searching = state.filter.isActive();
        binding.filterBanner.setVisibility(searching && tab == R.id.tab_transactions ? View.VISIBLE : View.GONE);
        binding.filterBannerText.setText(getResources().getQuantityString(R.plurals.filter_banner,
                state.filterCount, state.filterCount));
        showPane(state);
    }

    private Integer filterFrom;
    private Integer filterTo;

    private void showFilterDialog() {
        com.nexora.app.databinding.DialogFilterBinding d = com.nexora.app.databinding.DialogFilterBinding.inflate(getLayoutInflater());
        TransactionFilter current = viewModel.currentFilter();
        filterFrom = current.fromDay;
        filterTo = current.toDay;
        d.inputFilterText.setText(current.text);
        if (current.minMinor != null) d.inputFilterMin.setText(Money.ofMinor(current.minMinor, CurrencyCode.DEFAULT).toBigDecimal().toPlainString());
        if (current.maxMinor != null) d.inputFilterMax.setText(Money.ofMinor(current.maxMinor, CurrencyCode.DEFAULT).toBigDecimal().toPlainString());
        Runnable refresh = () -> {
            d.buttonFilterFrom.setText(filterFrom == null ? getString(R.string.filter_any_date)
                    : com.nexora.app.core.time.DateFormats.longDate(java.time.LocalDate.ofEpochDay(filterFrom)));
            d.buttonFilterTo.setText(filterTo == null ? getString(R.string.filter_any_date)
                    : com.nexora.app.core.time.DateFormats.longDate(java.time.LocalDate.ofEpochDay(filterTo)));
        };
        refresh.run();
        d.buttonFilterFrom.setOnClickListener(v -> pickFilterDate(filterFrom, day -> { filterFrom = day; refresh.run(); }));
        d.buttonFilterTo.setOnClickListener(v -> pickFilterDate(filterTo, day -> { filterTo = day; refresh.run(); }));
        List<com.nexora.app.feature.finance.data.AccountEntity> accounts =
                lastState == null ? new ArrayList<>() : lastState.accounts;
        boolean several = accounts.size() > 1;
        d.labelFilterAccount.setVisibility(several ? View.VISIBLE : View.GONE);
        d.groupFilterAccount.setVisibility(several ? View.VISIBLE : View.GONE);
        com.nexora.app.core.ui.ChipUtils.add(d.groupFilterAccount, getLayoutInflater(), getString(R.string.filter_any_account), TransactionFilter.ANY_ACCOUNT);
        for (com.nexora.app.feature.finance.data.AccountEntity a : accounts) {
            com.nexora.app.core.ui.ChipUtils.add(d.groupFilterAccount, getLayoutInflater(), a.name, a.id);
        }
        com.nexora.app.core.ui.ChipUtils.check(d.groupFilterAccount, current.accountId);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.finance_menu_search)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setNeutralButton(R.string.filter_clear, (x, w) -> viewModel.setFilter(TransactionFilter.none()))
                .setPositiveButton(R.string.filter_apply, null)
                .create();
        dialog.setOnShowListener(x -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    Long min = parseOptional(d.inputFilterMin.getText());
                    Long max = parseOptional(d.inputFilterMax.getText());
                    boolean bad = false;
                    if (min != null && min < 0) { d.layoutFilterMin.setError(getString(R.string.filter_invalid_amount)); bad = true; }
                    if (max != null && max < 0) { d.layoutFilterMax.setError(getString(R.string.filter_invalid_amount)); bad = true; }
                    if (bad) return;
                    Object account = com.nexora.app.core.ui.ChipUtils.checkedTag(d.groupFilterAccount);
                    viewModel.setFilter(new TransactionFilter(String.valueOf(d.inputFilterText.getText()), min, max,
                            filterFrom, filterTo, account instanceof Long ? (Long) account : TransactionFilter.ANY_ACCOUNT));
                    dialog.dismiss();
                }));
        dialog.show();
    }

    /** Blank = null (no limit); an unreadable amount = -1, which the dialog reports. */
    @Nullable
    private static Long parseOptional(@Nullable CharSequence text) {
        String t = text == null ? "" : text.toString().trim();
        if (t.isEmpty()) return null;
        com.nexora.app.feature.finance.domain.AmountInput.Result parsed =
                com.nexora.app.feature.finance.domain.AmountInput.parse(t, true);
        return parsed.isValid() ? parsed.minor : Long.valueOf(-1L);
    }

    private void pickFilterDate(@Nullable Integer current, @NonNull java.util.function.IntConsumer onPicked) {
        long selection = (current == null ? lastState.today.toEpochDay() : current) * 86_400_000L;
        com.google.android.material.datepicker.MaterialDatePicker<Long> picker =
                com.google.android.material.datepicker.MaterialDatePicker.Builder.datePicker().setSelection(selection).build();
        picker.addOnPositiveButtonClickListener(millis -> onPicked.accept((int) (millis / 86_400_000L)));
        picker.show(getChildFragmentManager(), "filterDate");
    }

    private void showPane(@NonNull FinanceViewModel.State state) {
        boolean transactions = tab == R.id.tab_transactions;
        boolean budgets = tab == R.id.tab_budgets;
        boolean reports = tab == R.id.tab_reports;

        binding.fabAdd.setText(budgets ? R.string.finance_add_budget : R.string.finance_add_transaction);
        binding.fabAdd.setContentDescription(getString(budgets ? R.string.finance_add_budget : R.string.finance_add_transaction));
        binding.fabAdd.setVisibility(reports ? View.GONE : View.VISIBLE);

        transactionAdapter.submit(state.transactions, state.categories, state.today);
        budgetAdapter.submit(state.budgets, state.categories);
        renderReports(state);

        boolean emptyTransactions = transactions && state.transactions.isEmpty();
        boolean emptyBudgets = budgets && state.budgets.isEmpty();
        binding.transactionList.setVisibility(transactions && !emptyTransactions ? View.VISIBLE : View.GONE);
        binding.budgetList.setVisibility(budgets && !emptyBudgets ? View.VISIBLE : View.GONE);
        binding.reportsPane.setVisibility(reports ? View.VISIBLE : View.GONE);

        if (emptyTransactions) {
            if (state.filter.isActive()) {
                binding.emptyState.show(R.drawable.ic_search, R.string.filter_empty_title,
                        R.string.filter_empty_message, R.string.filter_clear,
                        v -> viewModel.setFilter(TransactionFilter.none()));
            } else if (state.hasAnyTransactions) {
                binding.emptyState.show(R.drawable.ic_wallet, R.string.finance_month_empty_title,
                        R.string.finance_month_empty_message, 0, null);
            } else {
                binding.emptyState.show(R.drawable.ic_wallet, R.string.finance_empty_title,
                        R.string.finance_empty_message, R.string.finance_add_transaction, v -> openTransactionEditor(0L));
            }
        } else if (emptyBudgets) {
            binding.emptyState.show(R.drawable.ic_trending_up, R.string.budgets_empty_title,
                    R.string.budgets_empty_message, R.string.finance_add_budget, v -> openBudgetEditor(0L));
        }
        binding.emptyState.setVisibility(emptyTransactions || emptyBudgets ? View.VISIBLE : View.GONE);
    }

    private void renderReports(@NonNull FinanceViewModel.State state) {
        List<String> labels = new ArrayList<>();
        List<Integer> income = new ArrayList<>();
        List<Integer> expenses = new ArrayList<>();
        StringBuilder description = new StringBuilder();
        for (FinanceCalculator.MonthStat stat : state.trend) {
            String label = stat.month.getMonth().getDisplayName(TextStyle.SHORT, Locale.getDefault());
            labels.add(label);
            income.add(wholeUnits(stat.summary.incomeMinor));
            expenses.add(wholeUnits(stat.summary.expensesMinor));
            description.append(label).append(": ")
                    .append(getString(R.string.finance_income)).append(' ').append(FinanceUi.money(stat.summary.incomeMinor))
                    .append(", ").append(getString(R.string.finance_expenses)).append(' ')
                    .append(FinanceUi.money(stat.summary.expensesMinor)).append(". ");
        }
        binding.trendChart.setData(labels, income, expenses);
        binding.trendChart.setContentDescription(description);

        binding.categoryTotals.removeAllViews();
        long max = state.expensesByCategory.isEmpty() ? 1 : state.expensesByCategory.get(0).totalMinor;
        LayoutInflater inflater = getLayoutInflater();
        for (FinanceCalculator.CategoryTotal total : state.expensesByCategory) {
            ItemCategoryTotalBinding row = ItemCategoryTotalBinding.inflate(inflater, binding.categoryTotals, false);
            FinanceCategoryEntity category = state.categories.get(total.categoryId);
            row.totalName.setText(category == null ? "" : category.name);
            row.totalAmount.setText(FinanceUi.money(total.totalMinor));
            row.totalBar.setProgress(max <= 0 ? 0 : (int) Math.min(100, total.totalMinor * 100 / max));
            binding.categoryTotals.addView(row.getRoot());
        }
        binding.noExpenses.setVisibility(state.expensesByCategory.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private static int wholeUnits(long minor) {
        return (int) Math.min(Integer.MAX_VALUE, minor / 100);
    }

    @NonNull
    private String monthTitle(@NonNull FinanceViewModel.State state) {
        String name = state.month.getMonth().getDisplayName(TextStyle.FULL, Locale.getDefault());
        return name.substring(0, 1).toUpperCase(Locale.getDefault()) + name.substring(1) + " " + state.month.getYear();
    }

    private void showOpeningBalanceDialog() {
        DialogOpeningBalanceBinding dialogBinding = DialogOpeningBalanceBinding.inflate(getLayoutInflater());
        long current = lastState == null ? 0L : lastState.mainOpeningMinor;
        if (current != 0L) {
            dialogBinding.inputOpening.setText(Money.ofMinor(current, CurrencyCode.DEFAULT).toBigDecimal().toPlainString());
        }
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.finance_set_opening_balance)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    AmountError error = viewModel.setOpeningBalance(
                            String.valueOf(dialogBinding.inputOpening.getText()));
                    if (error == null) {
                        dialog.dismiss();
                    } else {
                        dialogBinding.layoutOpening.setError(getString(FinanceUi.amountError(error)));
                    }
                }));
        dialog.show();
    }

    @Override
    public void onTransactionClicked(long transactionId) {
        openTransactionEditor(transactionId);
    }

    @Override
    public void onBudgetClicked(long budgetId) {
        openBudgetEditor(budgetId);
    }

    private void openTransactionEditor(long id) {
        Bundle args = new Bundle();
        args.putLong("transactionId", id);
        args.putString("type", TransactionType.EXPENSE.name());
        NavHostFragment.findNavController(this).navigate(R.id.transactionEditorFragment, args);
    }

    private void openBudgetEditor(long id) {
        Bundle args = new Bundle();
        args.putLong("budgetId", id);
        args.putInt("month", lastState == null ? 0 : MonthKey.of(lastState.month));
        NavHostFragment.findNavController(this).navigate(R.id.budgetEditorFragment, args);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
