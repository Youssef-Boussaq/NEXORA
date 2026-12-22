package com.nexora.app.feature.finance.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.nexora.app.core.common.ResultCallback;

import java.util.List;

/**
 * Single access point to finance data. Reads are observable LiveData; writes run on the disk thread and
 * report back on the main thread. Every write that can change spending re-checks the month's budgets.
 */
public interface FinanceRepository {

    /** All transactions, newest first. */
    @NonNull
    LiveData<List<FinanceTransactionEntity>> observeTransactions();

    @NonNull
    LiveData<List<FinanceCategoryEntity>> observeCategories();

    /** All budgets of all months. */
    @NonNull
    LiveData<List<BudgetEntity>> observeBudgets();

    /** The balance the user started with, in minor units; 0 until set. */
    @NonNull
    LiveData<Long> observeOpeningBalanceMinor();

    void loadTransaction(long id, @NonNull ResultCallback<FinanceTransactionEntity> callback);

    /** Inserts when {@code transaction.id == 0}, otherwise updates. Delivers the id. */
    void saveTransaction(@NonNull FinanceTransactionEntity transaction, @NonNull ResultCallback<Long> callback);

    /** Like {@link #saveTransaction} for background jobs: runs on the calling thread. Never call on the main thread. */
    long saveTransactionBlocking(@NonNull FinanceTransactionEntity transaction);

    void deleteTransaction(long id, @NonNull ResultCallback<Void> callback);

    void loadBudget(long id, @NonNull ResultCallback<BudgetEntity> callback);

    /** Inserts when {@code budget.id == 0}, otherwise updates. Fails if the month already has that budget. */
    void saveBudget(@NonNull BudgetEntity budget, @NonNull ResultCallback<Long> callback);

    void deleteBudget(long id, @NonNull ResultCallback<Void> callback);

    void setOpeningBalance(long amountMinor, @NonNull ResultCallback<Void> callback);
}
