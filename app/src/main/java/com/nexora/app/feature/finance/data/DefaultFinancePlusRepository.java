package com.nexora.app.feature.finance.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.time.Clock;
import com.nexora.app.feature.finance.domain.RecurringPlanner;
import com.nexora.app.feature.settings.data.UserProfileDao;
import com.nexora.app.feature.settings.data.UserProfileEntity;
import com.nexora.app.feature.tasks.domain.RecurrenceRules;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

public final class DefaultFinancePlusRepository implements FinancePlusRepository {

    static final int MAX_NAME = 40;

    private final FinancePlusDao dao;
    private final FinanceRepository finance;
    private final AppExecutors executors;
    private final Clock clock;
    private final BillReminderNotifier notifier;
    private final MediatorLiveData<List<AccountEntity>> accounts = new MediatorLiveData<>();
    private List<AccountEntity> rawAccounts;
    private long mainOpening;

    public DefaultFinancePlusRepository(@NonNull FinancePlusDao dao, @NonNull UserProfileDao profileDao,
                                        @NonNull FinanceRepository finance, @NonNull AppExecutors executors,
                                        @NonNull Clock clock, @NonNull BillReminderNotifier notifier) {
        this.dao = dao;
        this.finance = finance;
        this.executors = executors;
        this.clock = clock;
        this.notifier = notifier;
        accounts.addSource(dao.observeAccounts(), list -> {
            rawAccounts = list;
            publishAccounts();
        });
        accounts.addSource(profileDao.observe(), (UserProfileEntity profile) -> {
            mainOpening = profile == null ? 0L : profile.openingBalanceMinor;
            publishAccounts();
        });
    }

    private void publishAccounts() {
        if (rawAccounts == null) {
            return;
        }
        List<AccountEntity> resolved = new ArrayList<>(rawAccounts.size());
        for (AccountEntity account : rawAccounts) {
            AccountEntity copy = account.copy();
            if (copy.isDefault) {
                copy.openingBalanceMinor = mainOpening; // the main account's opening balance lives in the profile
            }
            resolved.add(copy);
        }
        accounts.setValue(resolved);
    }

    @NonNull @Override public LiveData<List<AccountEntity>> observeAccounts() { return accounts; }

    @NonNull @Override public LiveData<List<TransferEntity>> observeTransfers() { return dao.observeTransfers(); }

    @NonNull @Override public LiveData<List<SavingsGoalEntity>> observeGoals() { return dao.observeGoals(); }

    @NonNull @Override public LiveData<List<RecurringEntity>> observeRecurring() { return dao.observeRecurring(); }

    // ---- accounts and transfers

    @Override
    public void saveAccount(@NonNull AccountEntity account, @NonNull ResultCallback<Long> callback) {
        AccountEntity copy = account.copy();
        run(() -> {
            String name = copy.name.trim();
            if (name.isEmpty() || name.length() > MAX_NAME || copy.openingBalanceMinor < 0) {
                throw invalid("The account needs a name of up to 40 characters and no negative opening balance");
            }
            copy.name = name;
            if (copy.id == 0) {
                copy.isDefault = false;
                copy.sortOrder = dao.maxAccountOrder() + 1;
                return dao.insertAccount(copy);
            }
            AccountEntity stored = dao.getAccount(copy.id);
            if (stored == null) throw new FinanceException(FinanceException.Reason.NOT_FOUND, "No such account");
            stored.name = name;
            stored.type = copy.type;
            if (!stored.isDefault) stored.openingBalanceMinor = copy.openingBalanceMinor;
            dao.updateAccount(stored);
            return stored.id;
        }, callback);
    }

    @Override
    public void deleteAccount(long id, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            AccountEntity stored = dao.getAccount(id);
            if (stored == null) throw new FinanceException(FinanceException.Reason.NOT_FOUND, "No such account");
            if (stored.isDefault) throw new FinanceException(FinanceException.Reason.PROTECTED, "The main account stays");
            if (dao.countTransactionsOf(id) > 0 || dao.countTransfersOf(id) > 0 || dao.countRecurringOf(id) > 0) {
                throw new FinanceException(FinanceException.Reason.IN_USE, "The account is used");
            }
            dao.deleteAccount(id);
            return null;
        }, callback);
    }

    @Override
    public void saveTransfer(@NonNull TransferEntity transfer, @NonNull ResultCallback<Long> callback) {
        TransferEntity copy = transfer.copy();
        run(() -> {
            if (copy.fromAccountId == copy.toAccountId || copy.amountMinor <= 0
                    || dao.getAccount(copy.fromAccountId) == null || dao.getAccount(copy.toAccountId) == null
                    || copy.date > clock.today().toEpochDay()) {
                throw invalid("A transfer needs two different accounts, an amount above zero and a date up to today");
            }
            copy.id = 0;
            copy.createdAt = clock.nowMillis();
            return dao.insertTransfer(copy);
        }, callback);
    }

    @Override
    public void deleteTransfer(long id, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            dao.deleteTransfer(id);
            return null;
        }, callback);
    }

    // ---- goals

    @Override
    public void saveGoal(@NonNull SavingsGoalEntity goal, @NonNull ResultCallback<Long> callback) {
        SavingsGoalEntity copy = goal.copy();
        run(() -> {
            String name = copy.name.trim();
            if (name.isEmpty() || name.length() > MAX_NAME || copy.targetMinor <= 0) {
                throw invalid("A goal needs a name and a target above zero");
            }
            copy.name = name;
            long now = clock.nowMillis();
            copy.updatedAt = now;
            if (copy.id == 0) {
                copy.savedMinor = 0;
                copy.createdAt = now;
                return dao.insertGoal(copy);
            }
            SavingsGoalEntity stored = dao.getGoal(copy.id);
            if (stored == null) throw new FinanceException(FinanceException.Reason.NOT_FOUND, "No such goal");
            stored.name = name;
            stored.targetMinor = copy.targetMinor;
            stored.targetDate = copy.targetDate;
            stored.updatedAt = now;
            dao.updateGoal(stored);
            return stored.id;
        }, callback);
    }

    @Override
    public void adjustGoal(long id, long deltaMinor, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            SavingsGoalEntity stored = dao.getGoal(id);
            if (stored == null) throw new FinanceException(FinanceException.Reason.NOT_FOUND, "No such goal");
            stored.savedMinor = Math.max(0L, Math.addExact(stored.savedMinor, deltaMinor));
            stored.updatedAt = clock.nowMillis();
            dao.updateGoal(stored);
            return null;
        }, callback);
    }

    @Override
    public void deleteGoal(long id, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            dao.deleteGoal(id);
            return null;
        }, callback);
    }

    // ---- repeating transactions

    @Override
    public void loadRecurring(long id, @NonNull ResultCallback<RecurringEntity> callback) {
        run(() -> {
            RecurringEntity stored = dao.getRecurring(id);
            if (stored == null) throw new FinanceException(FinanceException.Reason.NOT_FOUND, "No such item");
            return stored;
        }, callback);
    }

    @Override
    public void saveRecurring(@NonNull RecurringEntity recurring, @NonNull ResultCallback<Long> callback) {
        RecurringEntity copy = recurring.copy();
        run(() -> {
            FinanceCategoryEntity category = dao.getCategory(copy.categoryId);
            if (copy.amountMinor <= 0 || category == null || category.type != copy.type
                    || dao.getAccount(copy.accountId) == null
                    || !RecurrenceRules.isValidInterval(copy.recurrenceType, copy.recurrenceInterval)
                    || !copy.recurrenceType.isRepeating()) {
                throw invalid("A repeating transaction needs an amount, a matching category, an account and a repeat");
            }
            copy.note = copy.note.trim();
            copy.anchorDay = LocalDate.ofEpochDay(copy.nextDate).getDayOfMonth();
            if (copy.id == 0) {
                copy.createdAt = clock.nowMillis();
                copy.lastRemindedFor = 0;
                return dao.insertRecurring(copy);
            }
            RecurringEntity stored = dao.getRecurring(copy.id);
            if (stored == null) throw new FinanceException(FinanceException.Reason.NOT_FOUND, "No such item");
            if (stored.nextDate != copy.nextDate) copy.lastRemindedFor = 0; // a new date deserves its own reminder
            else copy.lastRemindedFor = stored.lastRemindedFor;
            copy.createdAt = stored.createdAt;
            dao.updateRecurring(copy);
            return copy.id;
        }, callback);
    }

    @Override
    public void setRecurringActive(long id, boolean active, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            RecurringEntity stored = dao.getRecurring(id);
            if (stored == null) throw new FinanceException(FinanceException.Reason.NOT_FOUND, "No such item");
            stored.isActive = active;
            if (active) {
                stored.nextDate = RecurringPlanner.firstDateFrom(stored, clock.today()); // skip what a pause missed
            }
            dao.updateRecurring(stored);
            return null;
        }, callback);
    }

    @Override
    public void deleteRecurring(long id, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            dao.deleteRecurring(id);
            return null;
        }, callback);
    }

    @NonNull
    @Override
    public ProcessResult processDueBlocking(@NonNull LocalDate today) {
        int posted = 0;
        int reminders = 0;
        for (RecurringEntity item : dao.getActiveRecurring()) {
            RecurringPlanner.Plan plan = RecurringPlanner.plan(item, today);
            for (LocalDate day : plan.datesToPost) {
                FinanceTransactionEntity t = new FinanceTransactionEntity();
                t.type = item.type;
                t.amountMinor = item.amountMinor;
                t.categoryId = item.categoryId;
                t.accountId = item.accountId;
                t.date = (int) day.toEpochDay();
                t.note = item.note;
                finance.saveTransactionBlocking(t);
                posted++;
            }
            boolean moved = !plan.datesToPost.isEmpty();
            if (moved) {
                item.nextDate = plan.nextDate;
            }
            if (RecurringPlanner.reminderDue(item, today)) {
                FinanceCategoryEntity category = dao.getCategory(item.categoryId);
                String name = !item.note.isEmpty() ? item.note : category == null ? "" : category.name;
                notifier.notifyDueSoon(item.id, name, item.amountMinor, item.nextDate,
                        (int) (item.nextDate - today.toEpochDay()));
                item.lastRemindedFor = item.nextDate;
                reminders++;
                moved = true;
            }
            if (moved) {
                dao.updateRecurring(item);
            }
        }
        return new ProcessResult(posted, reminders);
    }

    // ---- categories

    @Override
    public void saveCategory(@NonNull FinanceCategoryEntity category, @NonNull ResultCallback<Long> callback) {
        FinanceCategoryEntity copy = new FinanceCategoryEntity();
        copy.id = category.id;
        copy.name = category.name.trim();
        copy.type = category.type;
        copy.iconKey = category.iconKey;
        copy.colorKey = category.colorKey;
        run(() -> {
            if (copy.name.isEmpty() || copy.name.length() > 30) {
                throw invalid("A category needs a name of up to 30 characters");
            }
            if (dao.countCategoryNamed(copy.type.name(), copy.name, copy.id) > 0) {
                throw new FinanceException(FinanceException.Reason.DUPLICATE, "That name is taken");
            }
            if (copy.id == 0) {
                copy.isDefault = false;
                return dao.insertCategory(copy);
            }
            FinanceCategoryEntity stored = dao.getCategory(copy.id);
            if (stored == null) throw new FinanceException(FinanceException.Reason.NOT_FOUND, "No such category");
            stored.name = copy.name; // the type of a category never changes: its transactions rely on it
            stored.iconKey = copy.iconKey;
            stored.colorKey = copy.colorKey;
            dao.updateCategory(stored);
            return stored.id;
        }, callback);
    }

    @Override
    public void deleteCategory(long id, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            FinanceCategoryEntity stored = dao.getCategory(id);
            if (stored == null) throw new FinanceException(FinanceException.Reason.NOT_FOUND, "No such category");
            if (stored.isDefault) throw new FinanceException(FinanceException.Reason.PROTECTED, "Built in");
            if (dao.countTransactionsIn(id) > 0 || dao.countBudgetsOf(id) > 0 || dao.countRecurringIn(id) > 0) {
                throw new FinanceException(FinanceException.Reason.IN_USE, "The category is used");
            }
            dao.deleteCustomCategory(id);
            return null;
        }, callback);
    }

    private static FinanceException invalid(String message) {
        return new FinanceException(FinanceException.Reason.INVALID, message);
    }

    private <T> void run(Callable<T> work, ResultCallback<T> callback) {
        executors.diskIO().execute(() -> {
            Result<T> result;
            try {
                result = Result.success(work.call());
            } catch (Exception e) {
                result = Result.failure(e);
            }
            Result<T> done = result;
            executors.mainThread().execute(() -> callback.onResult(done));
        });
    }
}
