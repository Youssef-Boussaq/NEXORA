package com.nexora.app.feature.finance.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface FinanceDao {

    // ---- transactions

    /** Newest first. The domain layer groups and totals them, so the rules live in one place. */
    @Query("SELECT * FROM transactions ORDER BY date DESC, id DESC")
    LiveData<List<FinanceTransactionEntity>> observeTransactions();

    @Query("SELECT * FROM transactions WHERE id = :id")
    FinanceTransactionEntity getTransaction(long id);

    @Insert
    long insertTransaction(FinanceTransactionEntity transaction);

    @Update
    int updateTransaction(FinanceTransactionEntity transaction);

    @Query("DELETE FROM transactions WHERE id = :id")
    int deleteTransaction(long id);

    @Query("SELECT COUNT(*) FROM transactions")
    int countTransactions();

    /** Opening balances of every account except the main one (whose opening balance lives in the profile). */
    @Query("SELECT COALESCE(SUM(openingBalanceMinor), 0) FROM account WHERE isDefault = 0")
    LiveData<Long> observeOtherAccountsOpening();

    // ---- categories

    @Query("SELECT * FROM finance_category ORDER BY type, id")
    LiveData<List<FinanceCategoryEntity>> observeCategories();

    @Query("SELECT * FROM finance_category ORDER BY type, id")
    List<FinanceCategoryEntity> getCategories();

    // ---- budgets

    @Query("SELECT * FROM budget ORDER BY month DESC, categoryId")
    LiveData<List<BudgetEntity>> observeBudgets();

    @Query("SELECT * FROM budget WHERE id = :id")
    BudgetEntity getBudget(long id);

    @Query("SELECT * FROM budget WHERE month = :month")
    List<BudgetEntity> getBudgetsForMonth(int month);

    @Insert
    long insertBudget(BudgetEntity budget);

    @Update
    int updateBudget(BudgetEntity budget);

    @Query("DELETE FROM budget WHERE id = :id")
    int deleteBudget(long id);

    // ---- sums used when checking budgets (exact integer sums, computed by SQLite)

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM transactions "
            + "WHERE type = 'EXPENSE' AND date BETWEEN :startDay AND :endDay")
    long sumExpenses(int startDay, int endDay);

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM transactions "
            + "WHERE type = 'EXPENSE' AND categoryId = :categoryId AND date BETWEEN :startDay AND :endDay")
    long sumExpensesForCategory(int startDay, int endDay, long categoryId);
}
