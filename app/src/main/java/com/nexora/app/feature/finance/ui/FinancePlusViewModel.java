package com.nexora.app.feature.finance.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.core.common.Result;
import com.nexora.app.core.time.Clock;
import com.nexora.app.feature.finance.data.AccountEntity;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.data.FinanceException;
import com.nexora.app.feature.finance.data.FinancePlusRepository;
import com.nexora.app.feature.finance.data.FinanceRepository;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;
import com.nexora.app.feature.finance.data.RecurringEntity;
import com.nexora.app.feature.finance.data.SavingsGoalEntity;
import com.nexora.app.feature.finance.data.TransferEntity;
import com.nexora.app.feature.finance.domain.AccountBalance;
import com.nexora.app.feature.finance.domain.AccountType;
import com.nexora.app.feature.finance.domain.AmountInput;
import com.nexora.app.feature.finance.domain.TransactionType;
import com.nexora.app.feature.tasks.domain.RecurrenceType;

import java.time.LocalDate;
import java.util.List;

/**
 * One ViewModel for the four Finance+ screens (accounts, goals, repeating transactions, categories). Each screen
 * observes only the list it needs; the actions validate the typed text and report with a one-shot message.
 */
public class FinancePlusViewModel extends ViewModel {

    private final FinancePlusRepository plus;
    private final Clock clock;
    private final LiveData<List<AccountEntity>> accounts;
    private final LiveData<List<FinanceTransactionEntity>> transactions;
    private final LiveData<List<TransferEntity>> transfers;
    private final LiveData<List<FinanceCategoryEntity>> categories;
    private final MediatorLiveData<List<AccountBalance>> balances = new MediatorLiveData<>();
    private final MutableLiveData<Event<Integer>> messages = new MutableLiveData<>();

    public FinancePlusViewModel(@NonNull FinanceRepository finance, @NonNull FinancePlusRepository plus,
                                @NonNull Clock clock) {
        this.plus = plus;
        this.clock = clock;
        this.accounts = plus.observeAccounts();
        this.transactions = finance.observeTransactions();
        this.transfers = plus.observeTransfers();
        this.categories = finance.observeCategories();
        balances.addSource(accounts, ignored -> rebuildBalances());
        balances.addSource(transactions, ignored -> rebuildBalances());
        balances.addSource(transfers, ignored -> rebuildBalances());
    }

    private void rebuildBalances() {
        List<AccountEntity> a = accounts.getValue();
        List<FinanceTransactionEntity> t = transactions.getValue();
        List<TransferEntity> m = transfers.getValue();
        if (a != null && t != null && m != null) {
            balances.setValue(AccountBalance.of(a, t, m));
        }
    }

    @NonNull public LiveData<List<AccountBalance>> getBalances() { return balances; }
    @NonNull public LiveData<List<AccountEntity>> getAccounts() { return accounts; }
    @NonNull public LiveData<List<TransferEntity>> getTransfers() { return transfers; }
    @NonNull public LiveData<List<SavingsGoalEntity>> getGoals() { return plus.observeGoals(); }
    @NonNull public LiveData<List<RecurringEntity>> getRecurring() { return plus.observeRecurring(); }
    @NonNull public LiveData<List<FinanceCategoryEntity>> getCategories() { return categories; }
    @NonNull public LiveData<Event<Integer>> getMessages() { return messages; }

    @NonNull
    public LocalDate today() {
        return clock.today();
    }

    // ---- accounts

    /** @return null when accepted, otherwise the message to show on the field. */
    @Nullable
    public Integer saveAccount(long id, @NonNull String name, @NonNull AccountType type, @NonNull String opening) {
        AmountInput.Result parsed = AmountInput.parse(opening.trim().isEmpty() ? "0" : opening, true);
        if (!parsed.isValid()) return FinanceUi.amountError(parsed.error);
        if (name.trim().isEmpty() || name.trim().length() > 40) return R.string.account_invalid;
        AccountEntity account = new AccountEntity();
        account.id = id;
        account.name = name;
        account.type = type;
        account.openingBalanceMinor = parsed.minor;
        plus.saveAccount(account, r -> report(r, R.string.account_saved));
        return null;
    }

    public void deleteAccount(long id) {
        plus.deleteAccount(id, r -> report(r, R.string.account_deleted));
    }

    @Nullable
    public Integer saveTransfer(long fromId, long toId, @NonNull String amount, @NonNull String note) {
        if (fromId == toId) return R.string.transfer_same;
        AmountInput.Result parsed = AmountInput.parse(amount, false);
        if (!parsed.isValid()) return FinanceUi.amountError(parsed.error);
        TransferEntity transfer = new TransferEntity();
        transfer.fromAccountId = fromId;
        transfer.toAccountId = toId;
        transfer.amountMinor = parsed.minor;
        transfer.date = (int) clock.today().toEpochDay();
        transfer.note = note.trim();
        plus.saveTransfer(transfer, r -> report(r, R.string.transfer_saved));
        return null;
    }

    public void deleteTransfer(long id) {
        plus.deleteTransfer(id, r -> report(r, R.string.transfer_deleted));
    }

    // ---- goals

    @Nullable
    public Integer saveGoal(long id, @NonNull String name, @NonNull String target, @Nullable Integer targetDate) {
        AmountInput.Result parsed = AmountInput.parse(target, false);
        if (!parsed.isValid()) return FinanceUi.amountError(parsed.error);
        if (name.trim().isEmpty() || name.trim().length() > 40) return R.string.goal_invalid;
        SavingsGoalEntity goal = new SavingsGoalEntity();
        goal.id = id;
        goal.name = name;
        goal.targetMinor = parsed.minor;
        goal.targetDate = targetDate;
        plus.saveGoal(goal, r -> report(r, R.string.goal_saved));
        return null;
    }

    @Nullable
    public Integer adjustGoal(long id, @NonNull String amount, boolean add) {
        AmountInput.Result parsed = AmountInput.parse(amount, false);
        if (!parsed.isValid()) return FinanceUi.amountError(parsed.error);
        plus.adjustGoal(id, add ? parsed.minor : -parsed.minor, r -> report(r, R.string.goal_saved));
        return null;
    }

    public void deleteGoal(long id) {
        plus.deleteGoal(id, r -> report(r, R.string.goal_deleted));
    }

    // ---- repeating transactions

    @Nullable
    public Integer saveRecurring(long id, @NonNull TransactionType type, @NonNull String amount, long categoryId,
                                 long accountId, @NonNull String note, @NonNull RecurrenceType repeat,
                                 int interval, int nextDate, int remindDaysBefore, boolean active) {
        AmountInput.Result parsed = AmountInput.parse(amount, false);
        if (!parsed.isValid()) return FinanceUi.amountError(parsed.error);
        if (categoryId == 0) return R.string.error_category_required;
        RecurringEntity item = new RecurringEntity();
        item.id = id;
        item.type = type;
        item.amountMinor = parsed.minor;
        item.categoryId = categoryId;
        item.accountId = accountId;
        item.note = note;
        item.recurrenceType = repeat;
        item.recurrenceInterval = interval;
        item.nextDate = nextDate;
        item.remindDaysBefore = remindDaysBefore;
        item.isActive = active;
        plus.saveRecurring(item, r -> report(r, R.string.recurring_saved));
        return null;
    }

    public void setRecurringActive(long id, boolean active) {
        plus.setRecurringActive(id, active, r -> report(r, R.string.recurring_saved));
    }

    public void deleteRecurring(long id) {
        plus.deleteRecurring(id, r -> report(r, R.string.recurring_deleted));
    }

    // ---- categories

    @Nullable
    public Integer saveCategory(long id, @NonNull String name, @NonNull TransactionType type,
                                @NonNull String iconKey, @NonNull String colorKey) {
        if (name.trim().isEmpty() || name.trim().length() > 30) return R.string.category_invalid;
        FinanceCategoryEntity category = new FinanceCategoryEntity();
        category.id = id;
        category.name = name;
        category.type = type;
        category.iconKey = iconKey;
        category.colorKey = colorKey;
        plus.saveCategory(category, r -> report(r, R.string.category_saved));
        return null;
    }

    public void deleteCategory(long id) {
        plus.deleteCategory(id, r -> report(r, R.string.category_deleted));
    }

    private <T> void report(@NonNull Result<T> result, @StringRes int success) {
        messages.setValue(new Event<>(result.isSuccess() ? success : errorMessage(result.getError())));
    }

    @StringRes
    private static int errorMessage(@Nullable Throwable error) {
        if (error instanceof FinanceException) {
            FinanceException e = (FinanceException) error;
            String text = e.getMessage() == null ? "" : e.getMessage();
            switch (e.getReason()) {
                case PROTECTED: return text.contains("account") ? R.string.account_protected : R.string.category_protected;
                case IN_USE: return text.contains("account") ? R.string.account_in_use : R.string.category_in_use;
                case DUPLICATE: return R.string.category_duplicate;
                case INVALID: return R.string.recurring_invalid;
                default: return R.string.error_generic;
            }
        }
        return R.string.error_generic;
    }
}
