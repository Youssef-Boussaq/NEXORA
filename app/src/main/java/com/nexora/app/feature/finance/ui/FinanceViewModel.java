package com.nexora.app.feature.finance.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.feature.finance.data.AccountEntity;
import com.nexora.app.feature.finance.data.BudgetEntity;
import com.nexora.app.feature.finance.data.FinancePlusRepository;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.data.FinanceRepository;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;
import com.nexora.app.feature.finance.domain.AmountError;
import com.nexora.app.feature.finance.domain.AmountInput;
import com.nexora.app.feature.finance.domain.FinanceCalculator;
import com.nexora.app.feature.finance.domain.TransactionFilter;
import com.nexora.app.feature.finance.domain.TransactionListItem;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * State shared by the three Finance tabs (transactions, budgets, reports): the selected month, the balance
 * and every figure derived from the transaction list. The fragments only draw it.
 */
public class FinanceViewModel extends ViewModel {

    /** Immutable screen state. */
    public static final class State {
        @NonNull public final LocalDate today;
        @NonNull public final YearMonth month;
        public final boolean canGoNext;
        public final long openingBalanceMinor;
        public final long balanceMinor;
        @NonNull public final FinanceCalculator.PeriodSummary monthSummary;
        @NonNull public final FinanceCalculator.PeriodSummary todaySummary;
        @NonNull public final FinanceCalculator.PeriodSummary weekSummary;
        @NonNull public final List<TransactionListItem> transactions;
        @NonNull public final List<FinanceCalculator.BudgetRow> budgets;
        @NonNull public final List<FinanceCalculator.MonthStat> trend;
        @NonNull public final List<FinanceCalculator.CategoryTotal> expensesByCategory;
        @NonNull public final Map<Long, FinanceCategoryEntity> categories;
        /** False when no transaction exists at all (shows the "first transaction" empty state). */
        public final boolean hasAnyTransactions;
        /** What the user is searching for; "active" means the list shows matches from every month. */
        @NonNull public final TransactionFilter filter;
        public final int filterCount;
        @NonNull public final List<AccountEntity> accounts;
        /** Opening balance of the main account alone (the one the "opening balance" dialog edits). */
        public final long mainOpeningMinor;

        State(@NonNull LocalDate today, @NonNull YearMonth month, boolean canGoNext, long openingBalanceMinor,
              long balanceMinor, @NonNull FinanceCalculator.PeriodSummary monthSummary,
              @NonNull FinanceCalculator.PeriodSummary todaySummary, @NonNull FinanceCalculator.PeriodSummary weekSummary,
              @NonNull List<TransactionListItem> transactions, @NonNull List<FinanceCalculator.BudgetRow> budgets,
              @NonNull List<FinanceCalculator.MonthStat> trend,
              @NonNull List<FinanceCalculator.CategoryTotal> expensesByCategory,
              @NonNull Map<Long, FinanceCategoryEntity> categories, boolean hasAnyTransactions,
              @NonNull TransactionFilter filter, int filterCount, @NonNull List<AccountEntity> accounts,
              long mainOpeningMinor) {
            this.filter = filter;
            this.filterCount = filterCount;
            this.accounts = accounts;
            this.mainOpeningMinor = mainOpeningMinor;
            this.today = today;
            this.month = month;
            this.canGoNext = canGoNext;
            this.openingBalanceMinor = openingBalanceMinor;
            this.balanceMinor = balanceMinor;
            this.monthSummary = monthSummary;
            this.todaySummary = todaySummary;
            this.weekSummary = weekSummary;
            this.transactions = transactions;
            this.budgets = budgets;
            this.trend = trend;
            this.expensesByCategory = expensesByCategory;
            this.categories = categories;
            this.hasAnyTransactions = hasAnyTransactions;
        }
    }

    /** Months shown in the income/expense and savings trend reports. */
    public static final int TREND_MONTHS = 6;

    private final FinanceRepository repository;
    private final LiveData<List<FinanceTransactionEntity>> transactions;
    private final LiveData<List<FinanceCategoryEntity>> categories;
    private final LiveData<List<BudgetEntity>> budgets;
    private final LiveData<Long> openingBalance;
    private final LiveData<LocalDate> today;
    private final LiveData<List<AccountEntity>> accounts;
    private final MutableLiveData<TransactionFilter> filter = new MutableLiveData<>(TransactionFilter.none());
    private final MutableLiveData<YearMonth> month = new MutableLiveData<>();
    private final MediatorLiveData<State> state = new MediatorLiveData<>();
    private final MutableLiveData<Event<Integer>> messages = new MutableLiveData<>();

    public FinanceViewModel(@NonNull FinanceRepository repository, @NonNull FinancePlusRepository plus,
                            @NonNull LiveData<LocalDate> today) {
        this.repository = repository;
        this.accounts = plus.observeAccounts();
        this.transactions = repository.observeTransactions();
        this.categories = repository.observeCategories();
        this.budgets = repository.observeBudgets();
        this.openingBalance = repository.observeOpeningBalanceMinor();
        this.today = today;
        state.addSource(transactions, ignored -> rebuild());
        state.addSource(categories, ignored -> rebuild());
        state.addSource(budgets, ignored -> rebuild());
        state.addSource(openingBalance, ignored -> rebuild());
        state.addSource(today, ignored -> rebuild());
        state.addSource(month, ignored -> rebuild());
        state.addSource(accounts, ignored -> rebuild());
        state.addSource(filter, ignored -> rebuild());
    }

    @NonNull
    public LiveData<State> getState() {
        return state;
    }

    /** One-shot snackbar messages (string resource ids). */
    @NonNull
    public LiveData<Event<Integer>> getMessages() {
        return messages;
    }

    public void showPreviousMonth() {
        YearMonth current = shownMonth();
        if (current != null) {
            month.setValue(current.minusMonths(1));
        }
    }

    public void showNextMonth() {
        YearMonth current = shownMonth();
        LocalDate day = today.getValue();
        if (current != null && day != null && current.isBefore(YearMonth.from(day))) {
            month.setValue(current.plusMonths(1));
        }
    }

    /**
     * Saves the opening balance typed by the user.
     *
     * @return the problem with the text, or null when it was accepted and is being saved
     */
    @Nullable
    public AmountError setOpeningBalance(@NonNull String text) {
        AmountInput.Result parsed = AmountInput.parse(text, true);
        if (!parsed.isValid()) {
            return parsed.error;
        }
        repository.setOpeningBalance(parsed.minor, result ->
                messages.setValue(new Event<>(result.isSuccess()
                        ? R.string.finance_opening_balance_saved : R.string.error_generic)));
        return null;
    }

    public void setFilter(@NonNull TransactionFilter value) {
        filter.setValue(value);
    }

    @NonNull
    public TransactionFilter currentFilter() {
        TransactionFilter value = filter.getValue();
        return value == null ? TransactionFilter.none() : value;
    }

    public void deleteBudget(long budgetId) {
        repository.deleteBudget(budgetId, result ->
                messages.setValue(new Event<>(result.isSuccess() ? R.string.budget_deleted : R.string.error_generic)));
    }

    @Nullable
    private YearMonth shownMonth() {
        YearMonth shown = month.getValue();
        if (shown != null) {
            return shown;
        }
        LocalDate day = today.getValue();
        return day == null ? null : YearMonth.from(day);
    }

    private void rebuild() {
        List<FinanceTransactionEntity> all = transactions.getValue();
        List<FinanceCategoryEntity> allCategories = categories.getValue();
        List<BudgetEntity> allBudgets = budgets.getValue();
        Long opening = openingBalance.getValue();
        List<AccountEntity> allAccounts = accounts.getValue();
        LocalDate day = today.getValue();
        if (all == null || allCategories == null || allBudgets == null || allAccounts == null || day == null) {
            return; // wait until every source has delivered its first value
        }
        long openingMinor = opening == null ? 0L : opening;
        YearMonth shown = shownMonth();
        Map<Long, FinanceCategoryEntity> byId = new HashMap<>();
        for (FinanceCategoryEntity category : allCategories) {
            byId.put(category.id, category);
        }
        TransactionFilter active = currentFilter();
        long mainOpening = 0L;
        Map<Long, String> accountNames = new HashMap<>();
        for (AccountEntity account : allAccounts) {
            accountNames.put(account.id, account.name);
            if (account.isDefault) mainOpening = account.openingBalanceMinor;
        }
        List<TransactionListItem> list;
        int found = 0;
        if (active.isActive()) {
            List<FinanceTransactionEntity> matches = new ArrayList<>();
            for (FinanceTransactionEntity t : all) {
                FinanceCategoryEntity category = byId.get(t.categoryId);
                if (active.matches(t, category == null ? null : category.name, accountNames.get(t.accountId))) {
                    matches.add(t);
                }
            }
            found = matches.size();
            list = FinanceCalculator.dayList(matches);
        } else {
            list = FinanceCalculator.monthList(all, shown);
        }
        state.setValue(new State(
                day,
                shown,
                shown.isBefore(YearMonth.from(day)),
                openingMinor,
                FinanceCalculator.balanceMinor(all, openingMinor),
                FinanceCalculator.month(all, shown),
                FinanceCalculator.day(all, day),
                FinanceCalculator.week(all, day),
                list,
                FinanceCalculator.budgetRows(allBudgets, all, shown),
                FinanceCalculator.trend(all, shown, TREND_MONTHS),
                FinanceCalculator.expensesByCategory(all, shown),
                byId,
                !all.isEmpty(), active, found, allAccounts, mainOpening));
    }
}
