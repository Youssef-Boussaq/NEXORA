package com.nexora.app.feature.finance;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.feature.finance.data.AccountEntity;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.data.FinancePlusRepository;
import com.nexora.app.feature.finance.data.RecurringEntity;
import com.nexora.app.feature.finance.data.SavingsGoalEntity;
import com.nexora.app.feature.finance.data.TransferEntity;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** In-memory {@link FinancePlusRepository} for ViewModel tests: it records what was asked and always succeeds. */
public final class FakeFinancePlusRepository implements FinancePlusRepository {

    public final MutableLiveData<List<AccountEntity>> accounts = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<List<TransferEntity>> transfers = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<List<SavingsGoalEntity>> goals = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<List<RecurringEntity>> recurring = new MutableLiveData<>(new ArrayList<>());

    public final List<AccountEntity> savedAccounts = new ArrayList<>();
    public final List<TransferEntity> savedTransfers = new ArrayList<>();
    public final List<SavingsGoalEntity> savedGoals = new ArrayList<>();
    public final List<RecurringEntity> savedRecurring = new ArrayList<>();
    public final List<FinanceCategoryEntity> savedCategories = new ArrayList<>();
    public final List<Long> adjusted = new ArrayList<>();

    public FakeFinancePlusRepository() {
        AccountEntity main = new AccountEntity();
        main.id = AccountEntity.DEFAULT_ID;
        main.name = "Main account";
        main.isDefault = true;
        List<AccountEntity> list = new ArrayList<>();
        list.add(main);
        accounts.setValue(list);
    }

    @NonNull @Override public LiveData<List<AccountEntity>> observeAccounts() { return accounts; }
    @NonNull @Override public LiveData<List<TransferEntity>> observeTransfers() { return transfers; }
    @NonNull @Override public LiveData<List<SavingsGoalEntity>> observeGoals() { return goals; }
    @NonNull @Override public LiveData<List<RecurringEntity>> observeRecurring() { return recurring; }

    @Override public void saveAccount(@NonNull AccountEntity account, @NonNull ResultCallback<Long> callback) {
        savedAccounts.add(account.copy());
        callback.onResult(Result.success(1L));
    }

    @Override public void deleteAccount(long id, @NonNull ResultCallback<Void> callback) { callback.onResult(Result.success(null)); }

    @Override public void saveTransfer(@NonNull TransferEntity transfer, @NonNull ResultCallback<Long> callback) {
        savedTransfers.add(transfer.copy());
        callback.onResult(Result.success(1L));
    }

    @Override public void deleteTransfer(long id, @NonNull ResultCallback<Void> callback) { callback.onResult(Result.success(null)); }

    @Override public void saveGoal(@NonNull SavingsGoalEntity goal, @NonNull ResultCallback<Long> callback) {
        savedGoals.add(goal.copy());
        callback.onResult(Result.success(1L));
    }

    @Override public void adjustGoal(long id, long deltaMinor, @NonNull ResultCallback<Void> callback) {
        adjusted.add(deltaMinor);
        callback.onResult(Result.success(null));
    }

    @Override public void deleteGoal(long id, @NonNull ResultCallback<Void> callback) { callback.onResult(Result.success(null)); }

    @Override public void loadRecurring(long id, @NonNull ResultCallback<RecurringEntity> callback) {
        callback.onResult(Result.failure(new IllegalStateException("missing")));
    }

    @Override public void saveRecurring(@NonNull RecurringEntity item, @NonNull ResultCallback<Long> callback) {
        savedRecurring.add(item.copy());
        callback.onResult(Result.success(1L));
    }

    @Override public void setRecurringActive(long id, boolean active, @NonNull ResultCallback<Void> callback) { callback.onResult(Result.success(null)); }

    @Override public void deleteRecurring(long id, @NonNull ResultCallback<Void> callback) { callback.onResult(Result.success(null)); }

    @Override public void saveCategory(@NonNull FinanceCategoryEntity category, @NonNull ResultCallback<Long> callback) {
        savedCategories.add(category);
        callback.onResult(Result.success(1L));
    }

    @Override public void deleteCategory(long id, @NonNull ResultCallback<Void> callback) { callback.onResult(Result.success(null)); }

    @NonNull @Override public ProcessResult processDueBlocking(@NonNull LocalDate today) { return new ProcessResult(0, 0); }
}
