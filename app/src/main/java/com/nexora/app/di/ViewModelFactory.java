package com.nexora.app.di;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.nexora.app.feature.dashboard.ui.DashboardViewModel;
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
        if (modelClass.isAssignableFrom(DashboardViewModel.class)) {
            return (T) new DashboardViewModel(container.taskRepository(), container.today());
        }
        throw new IllegalArgumentException("Unknown ViewModel class: " + modelClass.getName());
    }
}
