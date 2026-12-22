package com.nexora.app.feature.finance.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.time.Clock;
import com.nexora.app.feature.finance.domain.BudgetEvaluator;
import com.nexora.app.feature.finance.domain.MonthKey;
import com.nexora.app.feature.settings.data.UserProfileDao;
import com.nexora.app.feature.settings.data.UserProfileEntity;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;

public final class DefaultFinanceRepository implements FinanceRepository {

    private final FinanceDao dao;
    private final UserProfileDao profileDao;
    private final AppExecutors executors;
    private final Clock clock;
    private final BudgetAlertNotifier notifier;
    private final MediatorLiveData<Long> openingBalance = new MediatorLiveData<>();
    private long mainOpening;
    private long otherOpening;

    public DefaultFinanceRepository(@NonNull FinanceDao dao, @NonNull UserProfileDao profileDao,
                                    @NonNull AppExecutors executors, @NonNull Clock clock,
                                    @NonNull BudgetAlertNotifier notifier) {
        this.dao = dao;
        this.profileDao = profileDao;
        this.executors = executors;
        this.clock = clock;
        this.notifier = notifier;
        // The total opening balance: the main account's (kept in the profile) plus every other account's.
        openingBalance.addSource(profileDao.observe(), profile -> {
            mainOpening = profile == null ? 0L : profile.openingBalanceMinor;
            openingBalance.setValue(mainOpening + otherOpening);
        });
        openingBalance.addSource(dao.observeOtherAccountsOpening(), others -> {
            otherOpening = others == null ? 0L : others;
            openingBalance.setValue(mainOpening + otherOpening);
        });
    }

    @NonNull @Override public LiveData<List<FinanceTransactionEntity>> observeTransactions() { return dao.observeTransactions(); }

    @NonNull @Override public LiveData<List<FinanceCategoryEntity>> observeCategories() { return dao.observeCategories(); }

    @NonNull @Override public LiveData<List<BudgetEntity>> observeBudgets() { return dao.observeBudgets(); }

    @NonNull @Override public LiveData<Long> observeOpeningBalanceMinor() { return openingBalance; }

    @Override
    public void loadTransaction(long id, @NonNull ResultCallback<FinanceTransactionEntity> callback) {
        run(() -> {
            FinanceTransactionEntity t = dao.getTransaction(id);
            if (t == null) throw new IllegalStateException("Transaction " + id + " not found");
            return t;
        }, callback);
    }

    @Override
    public void saveTransaction(@NonNull FinanceTransactionEntity transaction, @NonNull ResultCallback<Long> callback) {
        FinanceTransactionEntity copy = transaction.copy(); // the caller may keep editing its instance
        run(() -> persist(copy), callback);
    }

    @Override
    public long saveTransactionBlocking(@NonNull FinanceTransactionEntity transaction) {
        return persist(transaction.copy());
    }

    private long persist(FinanceTransactionEntity copy) {
        if (copy.amountMinor <= 0) {
            throw new IllegalArgumentException("The amount must be greater than zero");
        }
        long now = clock.nowMillis();
        copy.updatedAt = now;
        FinanceTransactionEntity previous = copy.id == 0 ? null : dao.getTransaction(copy.id);
        if (copy.id == 0) {
            if (copy.uuid.isEmpty()) copy.uuid = UUID.randomUUID().toString();
            copy.createdAt = now;
            copy.id = dao.insertTransaction(copy);
        } else {
            if (previous == null) throw new IllegalStateException("Transaction " + copy.id + " not found");
            copy.createdAt = previous.createdAt;
            dao.updateTransaction(copy);
        }
        checkBudgets(MonthKey.ofEpochDay(copy.date));
        if (previous != null && MonthKey.ofEpochDay(previous.date) != MonthKey.ofEpochDay(copy.date)) {
            checkBudgets(MonthKey.ofEpochDay(previous.date)); // moved out of its old month
        }
        return copy.id;
    }

    @Override
    public void deleteTransaction(long id, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            FinanceTransactionEntity previous = dao.getTransaction(id);
            dao.deleteTransaction(id);
            if (previous != null) {
                checkBudgets(MonthKey.ofEpochDay(previous.date)); // spending fell: lower the remembered alert level
            }
            return null;
        }, callback);
    }

    @Override
    public void loadBudget(long id, @NonNull ResultCallback<BudgetEntity> callback) {
        run(() -> {
            BudgetEntity b = dao.getBudget(id);
            if (b == null) throw new IllegalStateException("Budget " + id + " not found");
            return b;
        }, callback);
    }

    @Override
    public void saveBudget(@NonNull BudgetEntity budget, @NonNull ResultCallback<Long> callback) {
        BudgetEntity copy = budget.copy();
        run(() -> {
            if (copy.limitMinor <= 0) {
                throw new IllegalArgumentException("The limit must be greater than zero");
            }
            if (copy.id == 0) {
                copy.lastAlertLevel = BudgetEvaluator.LEVEL_OK;
                copy.id = dao.insertBudget(copy); // the unique (month, category) index rejects a duplicate
            } else {
                dao.updateBudget(copy);
            }
            checkBudgets(copy.month);
            return copy.id;
        }, callback);
    }

    @Override
    public void deleteBudget(long id, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            dao.deleteBudget(id);
            return null;
        }, callback);
    }

    @Override
    public void setOpeningBalance(long amountMinor, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            if (amountMinor < 0) {
                throw new IllegalArgumentException("The opening balance cannot be negative");
            }
            long now = clock.nowMillis();
            UserProfileEntity profile = profileDao.get();
            if (profile == null) {
                profile = new UserProfileEntity();
                profile.createdAt = now;
            }
            profile.openingBalanceMinor = amountMinor;
            profile.updatedAt = now;
            profileDao.upsert(profile);
            return null;
        }, callback);
    }

    /**
     * Compares each budget of the month with what has been spent. A new, higher level raises one alert; a lower
     * level (spending fell, or the limit was raised) just lowers the remembered level, so a later overspend
     * alerts again but the same overspend never repeats.
     */
    private void checkBudgets(int month) {
        List<BudgetEntity> budgets = dao.getBudgetsForMonth(month);
        if (budgets.isEmpty()) {
            return;
        }
        int start = MonthKey.startDay(month);
        int end = MonthKey.endDay(month);
        for (BudgetEntity budget : budgets) {
            long spent = budget.categoryId == BudgetEntity.OVERALL
                    ? dao.sumExpenses(start, end)
                    : dao.sumExpensesForCategory(start, end, budget.categoryId);
            int level = BudgetEvaluator.level(spent, budget.limitMinor);
            if (level == budget.lastAlertLevel) {
                continue;
            }
            if (level > budget.lastAlertLevel) {
                notifier.notifyBudget(budget.id, categoryName(budget.categoryId), level, spent, budget.limitMinor);
            }
            budget.lastAlertLevel = level;
            dao.updateBudget(budget);
        }
    }

    @Nullable
    private String categoryName(long categoryId) {
        if (categoryId == BudgetEntity.OVERALL) {
            return null;
        }
        for (FinanceCategoryEntity category : dao.getCategories()) {
            if (category.id == categoryId) {
                return category.name;
            }
        }
        return null;
    }

    private <T> void run(Callable<T> work, ResultCallback<T> callback) {
        executors.diskIO().execute(() -> {
            Result<T> result;
            try {
                result = Result.success(work.call());
            } catch (Exception e) {
                result = Result.failure(e);
            }
            Result<T> finalResult = result;
            executors.mainThread().execute(() -> callback.onResult(finalResult));
        });
    }
}
