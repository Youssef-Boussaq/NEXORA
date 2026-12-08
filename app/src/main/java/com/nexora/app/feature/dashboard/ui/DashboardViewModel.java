package com.nexora.app.feature.dashboard.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.ViewModel;

import com.nexora.app.feature.dashboard.domain.ProductivityCalculator;
import com.nexora.app.feature.finance.data.FinanceRepository;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;
import com.nexora.app.feature.finance.domain.FinanceCalculator;
import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.habits.data.HabitRepository;
import com.nexora.app.feature.habits.domain.HabitListBuilder;
import com.nexora.app.feature.settings.data.ProfileRepository;
import com.nexora.app.feature.settings.data.UserProfileEntity;
import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.data.TaskRepository;
import com.nexora.app.feature.tasks.domain.TaskListBuilder;
import com.nexora.app.feature.tasks.domain.TaskStatsCalculator;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Dashboard logic. It owns no rules of its own: it reuses the Tasks, Habits and Finance domain classes, so the
 * numbers here always match the module screens.
 */
public class DashboardViewModel extends ViewModel {

    private static final int UP_NEXT_LIMIT = 3;

    /** Immutable screen state. */
    public static final class State {
        @NonNull public final LocalDate today;
        @NonNull public final TaskStatsCalculator.Summary tasks;
        @NonNull public final List<TaskEntity> upNext;
        @NonNull public final HabitListBuilder.Summary habits;
        public final long balanceMinor;
        @NonNull public final FinanceCalculator.PeriodSummary month;
        public final boolean hasAnyTransactions;
        /** Empty when the user has not given a name. */
        @NonNull public final String name;
        /** Today's score, or null when nothing is planned. */
        @Nullable public final Integer productivity;

        State(@NonNull LocalDate today, @NonNull TaskStatsCalculator.Summary tasks, @NonNull List<TaskEntity> upNext,
              @NonNull HabitListBuilder.Summary habits, long balanceMinor,
              @NonNull FinanceCalculator.PeriodSummary month, boolean hasAnyTransactions,
              @NonNull String name) {
            this.name = name;
            this.productivity = ProductivityCalculator.score(
                    tasks.completed, tasks.total, habits.doneToday, habits.dueToday);
            this.today = today;
            this.tasks = tasks;
            this.upNext = upNext;
            this.habits = habits;
            this.balanceMinor = balanceMinor;
            this.month = month;
            this.hasAnyTransactions = hasAnyTransactions;
        }
    }

    private final LiveData<List<TaskEntity>> allTasks;
    private final LiveData<List<HabitEntity>> habits;
    private final LiveData<List<HabitCompletionEntity>> completions;
    private final LiveData<List<FinanceTransactionEntity>> transactions;
    private final LiveData<Long> openingBalance;
    private final LiveData<LocalDate> today;
    private final LiveData<UserProfileEntity> profile;
    private final MediatorLiveData<State> state = new MediatorLiveData<>();

    public DashboardViewModel(@NonNull TaskRepository tasks, @NonNull HabitRepository habitRepository,
                              @NonNull FinanceRepository finance, @NonNull ProfileRepository profiles,
                              @NonNull LiveData<LocalDate> today) {
        this.profile = profiles.observeProfile();
        this.allTasks = tasks.observeTasks();
        this.habits = habitRepository.observeHabits();
        this.completions = habitRepository.observeCompletions();
        this.transactions = finance.observeTransactions();
        this.openingBalance = finance.observeOpeningBalanceMinor();
        this.today = today;
        state.addSource(allTasks, ignored -> rebuild());
        state.addSource(habits, ignored -> rebuild());
        state.addSource(completions, ignored -> rebuild());
        state.addSource(transactions, ignored -> rebuild());
        state.addSource(openingBalance, ignored -> rebuild());
        state.addSource(today, ignored -> rebuild());
        state.addSource(profile, ignored -> rebuild());
    }

    @NonNull
    public LiveData<State> getState() {
        return state;
    }

    private void rebuild() {
        List<TaskEntity> taskList = allTasks.getValue();
        List<HabitEntity> habitList = habits.getValue();
        List<HabitCompletionEntity> completionList = completions.getValue();
        List<FinanceTransactionEntity> transactionList = transactions.getValue();
        Long opening = openingBalance.getValue();
        LocalDate day = today.getValue();
        if (taskList == null || habitList == null || completionList == null || transactionList == null || day == null) {
            return; // wait until every source has delivered its first value
        }
        long openingMinor = opening == null ? 0L : opening;
        UserProfileEntity user = profile.getValue(); // null until onboarding: greet without a name
        state.setValue(new State(
                day,
                TaskStatsCalculator.forToday(taskList, day),
                TaskListBuilder.nextTasks(taskList, day, UP_NEXT_LIMIT),
                HabitListBuilder.summary(habitList, completionList, day),
                FinanceCalculator.balanceMinor(transactionList, openingMinor),
                FinanceCalculator.month(transactionList, YearMonth.from(day)),
                !transactionList.isEmpty(),
                user == null ? "" : user.displayName));
    }
}
