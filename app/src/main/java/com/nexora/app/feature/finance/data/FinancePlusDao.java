package com.nexora.app.feature.finance.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

/** Accounts, transfers, savings goals, repeating transactions and category management (Phase 14). */
@Dao
public interface FinancePlusDao {

    // ---- accounts

    @Query("SELECT * FROM account ORDER BY sortOrder, id")
    LiveData<List<AccountEntity>> observeAccounts();

    @Query("SELECT * FROM account ORDER BY sortOrder, id")
    List<AccountEntity> getAccounts();

    @Query("SELECT * FROM account WHERE id = :id")
    AccountEntity getAccount(long id);

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM account")
    int maxAccountOrder();

    @Insert
    long insertAccount(AccountEntity account);

    @Update
    int updateAccount(AccountEntity account);

    @Query("DELETE FROM account WHERE id = :id AND isDefault = 0")
    int deleteAccount(long id);

    @Query("SELECT COUNT(*) FROM transactions WHERE accountId = :accountId")
    int countTransactionsOf(long accountId);

    @Query("SELECT COUNT(*) FROM transfer WHERE fromAccountId = :accountId OR toAccountId = :accountId")
    int countTransfersOf(long accountId);

    @Query("SELECT COUNT(*) FROM recurring_transaction WHERE accountId = :accountId")
    int countRecurringOf(long accountId);

    // ---- transfers

    @Query("SELECT * FROM transfer ORDER BY date DESC, id DESC")
    LiveData<List<TransferEntity>> observeTransfers();

    @Query("SELECT * FROM transfer ORDER BY date DESC, id DESC")
    List<TransferEntity> getTransfers();

    @Insert
    long insertTransfer(TransferEntity transfer);

    @Query("DELETE FROM transfer WHERE id = :id")
    int deleteTransfer(long id);

    // ---- savings goals

    @Query("SELECT * FROM savings_goal ORDER BY id")
    LiveData<List<SavingsGoalEntity>> observeGoals();

    @Query("SELECT * FROM savings_goal WHERE id = :id")
    SavingsGoalEntity getGoal(long id);

    @Insert
    long insertGoal(SavingsGoalEntity goal);

    @Update
    int updateGoal(SavingsGoalEntity goal);

    @Query("DELETE FROM savings_goal WHERE id = :id")
    int deleteGoal(long id);

    // ---- repeating transactions

    @Query("SELECT * FROM recurring_transaction ORDER BY isActive DESC, nextDate, id")
    LiveData<List<RecurringEntity>> observeRecurring();

    @Query("SELECT * FROM recurring_transaction WHERE isActive = 1 ORDER BY nextDate, id")
    List<RecurringEntity> getActiveRecurring();

    @Query("SELECT * FROM recurring_transaction WHERE id = :id")
    RecurringEntity getRecurring(long id);

    @Insert
    long insertRecurring(RecurringEntity recurring);

    @Update
    int updateRecurring(RecurringEntity recurring);

    @Query("DELETE FROM recurring_transaction WHERE id = :id")
    int deleteRecurring(long id);

    // ---- categories

    @Insert
    long insertCategory(FinanceCategoryEntity category);

    @Update
    int updateCategory(FinanceCategoryEntity category);

    @Query("DELETE FROM finance_category WHERE id = :id AND isDefault = 0")
    int deleteCustomCategory(long id);

    @Query("SELECT * FROM finance_category WHERE id = :id")
    FinanceCategoryEntity getCategory(long id);

    @Query("SELECT COUNT(*) FROM finance_category WHERE type = :type AND name = :name COLLATE NOCASE AND id != :exceptId")
    int countCategoryNamed(String type, String name, long exceptId);

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :categoryId")
    int countTransactionsIn(long categoryId);

    @Query("SELECT COUNT(*) FROM budget WHERE categoryId = :categoryId")
    int countBudgetsOf(long categoryId);

    @Query("SELECT COUNT(*) FROM recurring_transaction WHERE categoryId = :categoryId")
    int countRecurringIn(long categoryId);
}
