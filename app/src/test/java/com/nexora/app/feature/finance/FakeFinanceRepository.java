package com.nexora.app.feature.finance;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.feature.finance.data.BudgetEntity;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.data.FinanceRepository;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;

import java.util.ArrayList;
import java.util.List;

/** In-memory {@link FinanceRepository} that answers synchronously, for ViewModel tests. */
public final class FakeFinanceRepository implements FinanceRepository {

    public final MutableLiveData<List<FinanceTransactionEntity>> transactions = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<List<FinanceCategoryEntity>> categories = new MutableLiveData<>(TestFinance.categories());
    public final MutableLiveData<List<BudgetEntity>> budgets = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<Long> openingBalance = new MutableLiveData<>(0L);

    public final List<FinanceTransactionEntity> savedTransactions = new ArrayList<>();
    public final List<Long> deletedTransactions = new ArrayList<>();
    public final List<BudgetEntity> savedBudgets = new ArrayList<>();
    public final List<Long> deletedBudgets = new ArrayList<>();
    public final List<Long> openingBalanceCalls = new ArrayList<>();
    public boolean failNextWrite;
    private long nextId = 100;

    public void setTransactions(FinanceTransactionEntity... items) {
        List<FinanceTransactionEntity> list = new ArrayList<>();
        for (FinanceTransactionEntity t : items) list.add(t);
        transactions.setValue(list);
    }

    public void setBudgets(BudgetEntity... items) {
        List<BudgetEntity> list = new ArrayList<>();
        for (BudgetEntity b : items) list.add(b);
        budgets.setValue(list);
    }

    @NonNull @Override public LiveData<List<FinanceTransactionEntity>> observeTransactions() { return transactions; }
    @NonNull @Override public LiveData<List<FinanceCategoryEntity>> observeCategories() { return categories; }
    @NonNull @Override public LiveData<List<BudgetEntity>> observeBudgets() { return budgets; }
    @NonNull @Override public LiveData<Long> observeOpeningBalanceMinor() { return openingBalance; }

    @Override
    public void loadTransaction(long id, @NonNull ResultCallback<FinanceTransactionEntity> callback) {
        for (FinanceTransactionEntity t : transactions.getValue()) {
            if (t.id == id) {
                callback.onResult(Result.success(t.copy()));
                return;
            }
        }
        callback.onResult(Result.failure(new IllegalStateException("missing")));
    }

    @Override
    public long saveTransactionBlocking(@NonNull FinanceTransactionEntity transaction) {
        long[] id = new long[1];
        saveTransaction(transaction, r -> id[0] = r.isSuccess() ? r.getValue() : 0L);
        return id[0];
    }

    @Override
    public void saveTransaction(@NonNull FinanceTransactionEntity transaction, @NonNull ResultCallback<Long> callback) {
        if (consumeFailure(callback)) return;
        FinanceTransactionEntity copy = transaction.copy();
        if (copy.id == 0) copy.id = nextId++;
        savedTransactions.add(copy);
        List<FinanceTransactionEntity> updated = new ArrayList<>();
        boolean replaced = false;
        for (FinanceTransactionEntity t : transactions.getValue()) {
            if (t.id == copy.id) {
                updated.add(copy);
                replaced = true;
            } else {
                updated.add(t);
            }
        }
        if (!replaced) updated.add(copy);
        transactions.setValue(updated);
        callback.onResult(Result.success(copy.id));
    }

    @Override
    public void deleteTransaction(long id, @NonNull ResultCallback<Void> callback) {
        if (consumeFailure(callback)) return;
        deletedTransactions.add(id);
        List<FinanceTransactionEntity> updated = new ArrayList<>();
        for (FinanceTransactionEntity t : transactions.getValue()) {
            if (t.id != id) updated.add(t);
        }
        transactions.setValue(updated);
        callback.onResult(Result.success(null));
    }

    @Override
    public void loadBudget(long id, @NonNull ResultCallback<BudgetEntity> callback) {
        for (BudgetEntity b : budgets.getValue()) {
            if (b.id == id) {
                callback.onResult(Result.success(b.copy()));
                return;
            }
        }
        callback.onResult(Result.failure(new IllegalStateException("missing")));
    }

    @Override
    public void saveBudget(@NonNull BudgetEntity budget, @NonNull ResultCallback<Long> callback) {
        if (consumeFailure(callback)) return;
        for (BudgetEntity b : budgets.getValue()) {
            if (b.id != budget.id && b.month == budget.month && b.categoryId == budget.categoryId) {
                callback.onResult(Result.failure(new IllegalStateException("UNIQUE constraint failed")));
                return;
            }
        }
        BudgetEntity copy = budget.copy();
        if (copy.id == 0) copy.id = nextId++;
        savedBudgets.add(copy);
        List<BudgetEntity> updated = new ArrayList<>();
        boolean replaced = false;
        for (BudgetEntity b : budgets.getValue()) {
            if (b.id == copy.id) {
                updated.add(copy);
                replaced = true;
            } else {
                updated.add(b);
            }
        }
        if (!replaced) updated.add(copy);
        budgets.setValue(updated);
        callback.onResult(Result.success(copy.id));
    }

    @Override
    public void deleteBudget(long id, @NonNull ResultCallback<Void> callback) {
        if (consumeFailure(callback)) return;
        deletedBudgets.add(id);
        List<BudgetEntity> updated = new ArrayList<>();
        for (BudgetEntity b : budgets.getValue()) {
            if (b.id != id) updated.add(b);
        }
        budgets.setValue(updated);
        callback.onResult(Result.success(null));
    }

    @Override
    public void setOpeningBalance(long amountMinor, @NonNull ResultCallback<Void> callback) {
        if (consumeFailure(callback)) return;
        openingBalanceCalls.add(amountMinor);
        openingBalance.setValue(amountMinor);
        callback.onResult(Result.success(null));
    }

    private <T> boolean consumeFailure(ResultCallback<T> callback) {
        if (failNextWrite) {
            failNextWrite = false;
            callback.onResult(Result.failure(new RuntimeException("boom")));
            return true;
        }
        return false;
    }
}
