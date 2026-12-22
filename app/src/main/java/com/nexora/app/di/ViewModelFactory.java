package com.nexora.app.di;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.nexora.app.feature.dashboard.ui.DashboardViewModel;
import com.nexora.app.feature.finance.ui.BudgetEditorViewModel;
import com.nexora.app.feature.finance.ui.FinancePlusViewModel;
import com.nexora.app.feature.finance.ui.FinanceViewModel;
import com.nexora.app.feature.finance.ui.TransactionEditorViewModel;
import com.nexora.app.feature.habits.ui.HabitDetailViewModel;
import com.nexora.app.feature.habits.ui.HabitEditorViewModel;
import com.nexora.app.feature.habits.ui.HabitsViewModel;
import com.nexora.app.feature.backup.ui.DataViewModel;
import com.nexora.app.feature.security.ui.LockViewModel;
import com.nexora.app.feature.security.ui.SecurityViewModel;
import com.nexora.app.feature.settings.ui.OnboardingViewModel;
import com.nexora.app.feature.settings.ui.SettingsViewModel;
import com.nexora.app.feature.tasks.ui.TaskEditorViewModel;
import com.nexora.app.feature.tasks.ui.TaskInsightsViewModel;
import com.nexora.app.feature.tasks.ui.TasksViewModel;

/** Creates ViewModels with their dependencies taken from the {@link AppContainer}. */
public final class ViewModelFactory implements ViewModelProvider.Factory {

    private final AppContainer container;

    public ViewModelFactory(@NonNull AppContainer container) {
        this.container = container;
    }

    @SuppressWarnings("unchecked")
    @NonNull
    @Override
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        if (modelClass.isAssignableFrom(TasksViewModel.class)) {
            return (T) new TasksViewModel(container.taskRepository(), container.today());
        }
        if (modelClass.isAssignableFrom(TaskEditorViewModel.class)) {
            return (T) new TaskEditorViewModel(container.taskRepository(), container.clock());
        }
        if (modelClass.isAssignableFrom(TaskInsightsViewModel.class)) {
            return (T) new TaskInsightsViewModel(container.taskRepository(), container.today(), container.clock());
        }
        if (modelClass.isAssignableFrom(HabitsViewModel.class)) {
            return (T) new HabitsViewModel(container.habitRepository(), container.today());
        }
        if (modelClass.isAssignableFrom(HabitEditorViewModel.class)) {
            return (T) new HabitEditorViewModel(container.habitRepository(), container.clock());
        }
        if (modelClass.isAssignableFrom(HabitDetailViewModel.class)) {
            return (T) new HabitDetailViewModel(container.habitRepository(), container.today());
        }
        if (modelClass.isAssignableFrom(FinanceViewModel.class)) {
            return (T) new FinanceViewModel(container.financeRepository(), container.financePlusRepository(),
                    container.today());
        }
        if (modelClass.isAssignableFrom(FinancePlusViewModel.class)) {
            return (T) new FinancePlusViewModel(container.financeRepository(), container.financePlusRepository(),
                    container.clock());
        }
        if (modelClass.isAssignableFrom(TransactionEditorViewModel.class)) {
            return (T) new TransactionEditorViewModel(container.financeRepository(),
                    container.financePlusRepository(), container.clock());
        }
        if (modelClass.isAssignableFrom(BudgetEditorViewModel.class)) {
            return (T) new BudgetEditorViewModel(container.financeRepository());
        }
        if (modelClass.isAssignableFrom(DashboardViewModel.class)) {
            return (T) new DashboardViewModel(container.taskRepository(), container.habitRepository(),
                    container.financeRepository(), container.profileRepository(), container.today());
        }
        if (modelClass.isAssignableFrom(OnboardingViewModel.class)) {
            return (T) new OnboardingViewModel(container.profileRepository());
        }
        if (modelClass.isAssignableFrom(SettingsViewModel.class)) {
            return (T) new SettingsViewModel(container.profileRepository(), container.financeRepository());
        }
        if (modelClass.isAssignableFrom(DataViewModel.class)) {
            return (T) new DataViewModel(container.backupRepository(), container.clock());
        }
        if (modelClass.isAssignableFrom(LockViewModel.class)) {
            return (T) new LockViewModel(container.appLock(), container.dataEraser(), container.clock());
        }
        if (modelClass.isAssignableFrom(SecurityViewModel.class)) {
            return (T) new SecurityViewModel(container.appLock());
        }
        throw new IllegalArgumentException("Unknown ViewModel class: " + modelClass.getName());
    }
}
