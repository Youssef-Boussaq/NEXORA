package com.nexora.app.feature.finance.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.nexora.app.core.common.ResultCallback;

import java.time.LocalDate;
import java.util.List;

/**
 * Accounts and transfers, savings goals, repeating transactions and the user's own categories. Reads are
 * observable; writes run on the disk thread and report on the main thread. A rule that stops a write fails with
 * a {@link FinanceException}.
 */
public interface FinancePlusRepository {

    /** The main account's opening balance is the one from the profile, so it is always up to date here. */
    @NonNull
    LiveData<List<AccountEntity>> observeAccounts();

    @NonNull
    LiveData<List<TransferEntity>> observeTransfers();

    @NonNull
    LiveData<List<SavingsGoalEntity>> observeGoals();

    @NonNull
    LiveData<List<RecurringEntity>> observeRecurring();

    /** Inserts when {@code account.id == 0}. For the main account only the name and type change. */
    void saveAccount(@NonNull AccountEntity account, @NonNull ResultCallback<Long> callback);

    /** Fails with PROTECTED for the main account and IN_USE while it has transactions, transfers or repeats. */
    void deleteAccount(long id, @NonNull ResultCallback<Void> callback);

    void saveTransfer(@NonNull TransferEntity transfer, @NonNull ResultCallback<Long> callback);

    void deleteTransfer(long id, @NonNull ResultCallback<Void> callback);

    void saveGoal(@NonNull SavingsGoalEntity goal, @NonNull ResultCallback<Long> callback);

    /** Puts money aside (positive) or takes it back (negative); the saved amount never goes below zero. */
    void adjustGoal(long id, long deltaMinor, @NonNull ResultCallback<Void> callback);

    void deleteGoal(long id, @NonNull ResultCallback<Void> callback);

    void loadRecurring(long id, @NonNull ResultCallback<RecurringEntity> callback);

    void saveRecurring(@NonNull RecurringEntity recurring, @NonNull ResultCallback<Long> callback);

    /** Pausing stops it; switching it on again skips what was missed while it was paused. */
    void setRecurringActive(long id, boolean active, @NonNull ResultCallback<Void> callback);

    void deleteRecurring(long id, @NonNull ResultCallback<Void> callback);

    /** Inserts when {@code category.id == 0} (a custom category); otherwise changes name, icon and colour. */
    void saveCategory(@NonNull FinanceCategoryEntity category, @NonNull ResultCallback<Long> callback);

    /** Fails with PROTECTED for built-in categories and IN_USE while a transaction, budget or repeat uses it. */
    void deleteCategory(long id, @NonNull ResultCallback<Void> callback);

    /** What a background run did. */
    final class ProcessResult {
        public final int posted;
        public final int reminders;

        public ProcessResult(int posted, int reminders) {
            this.posted = posted;
            this.reminders = reminders;
        }
    }

    /**
     * Adds every repeating transaction that is due (today or earlier), moves each to its next date and sends the
     * "due soon" reminders. Never call on the main thread.
     */
    @NonNull
    ProcessResult processDueBlocking(@NonNull LocalDate today);
}
