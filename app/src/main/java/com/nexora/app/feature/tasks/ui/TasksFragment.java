package com.nexora.app.feature.tasks.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.core.ui.components.WeekStripView;
import com.nexora.app.databinding.FragmentTasksBinding;
import com.nexora.app.di.ViewModelFactory;
import com.nexora.app.feature.tasks.data.TaskCategoryEntity;
import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.domain.TaskQuery;
import com.nexora.app.feature.tasks.domain.TaskTab;
import com.nexora.app.feature.tasks.domain.WeekDays;

import java.util.ArrayList;
import java.util.List;

/** The planner: Today / Upcoming / Overdue / All, with filters, sorting and a add-task button. */
public class TasksFragment extends Fragment implements TaskListAdapter.Listener {

    private FragmentTasksBinding binding;
    private TasksViewModel viewModel;
    private TaskListAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTasksBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(NexoraApp.container(requireContext())))
                .get(TasksViewModel.class);

        adapter = new TaskListAdapter(this);
        binding.taskList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.taskList.setAdapter(adapter);
        binding.taskList.setItemAnimator(null); // rows change in place when ticked; no flicker

        binding.toolbar.inflateMenu(R.menu.tasks_toolbar);
        binding.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_filter) {
                new TaskFilterSheet().show(getChildFragmentManager(), "task_filter");
                return true;
            }
            if (item.getItemId() == R.id.action_search) {
                toggleSearch(binding.layoutSearch.getVisibility() != View.VISIBLE);
                return true;
            }
            if (item.getItemId() == R.id.action_insights) {
                NavHostFragment.findNavController(this).navigate(R.id.taskInsightsFragment);
                return true;
            }
            return false;
        });

        binding.tabs.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                viewModel.setTab(tabFor(checkedId));
            }
        });
        binding.inputSearch.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                viewModel.setSearch(s.toString());
            }
        });
        binding.layoutSearch.setEndIconOnClickListener(v -> toggleSearch(false));
        binding.fabAddTask.setOnClickListener(v -> openEditor(0L));
        binding.weekStrip.setOnDaySelectedListener(viewModel::selectDay);
        binding.weekPrevious.setOnClickListener(v -> viewModel.shiftWeek(-1));
        binding.weekNext.setOnClickListener(v -> viewModel.shiftWeek(1));

        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            Integer message = event.getContentIfNotHandled();
            if (message != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT)
                        .setAnchorView(binding.fabAddTask)
                        .show();
            }
        });
    }

    /** Shows or hides the search box; hiding it also ends the search. */
    private void toggleSearch(boolean open) {
        binding.layoutSearch.setVisibility(open ? View.VISIBLE : View.GONE);
        if (open) {
            binding.inputSearch.requestFocus();
        } else {
            binding.inputSearch.setText("");
        }
    }

    private void render(@NonNull TasksUiState state) {
        adapter.submit(state.items, state.today, state.categories);
        boolean searching = state.query.isSearching();
        if (searching && binding.layoutSearch.getVisibility() != View.VISIBLE) {
            binding.layoutSearch.setVisibility(View.VISIBLE); // e.g. after rotation
        }
        binding.tabs.setVisibility(searching ? View.GONE : View.VISIBLE); // a search looks at every task

        int tabButton = buttonFor(state.query.tab);
        if (binding.tabs.getCheckedButtonId() != tabButton) {
            binding.tabs.check(tabButton);
        }
        renderActiveFilters(state);
        renderWeek(state);

        boolean empty = state.items.isEmpty();
        binding.taskList.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            if (searching) {
                binding.emptyState.show(R.drawable.ic_search, R.string.tasks_search_empty_title,
                        R.string.tasks_search_empty_message, 0, null);
            } else if (!state.hasAnyTasks) {
                binding.emptyState.show(R.drawable.ic_tasks, R.string.tasks_empty_first_title,
                        R.string.tasks_empty_first_message, R.string.tasks_add, v -> openEditor(0L));
            } else if (state.query.hasActiveFilters()) {
                binding.emptyState.show(R.drawable.ic_filter_list, R.string.tasks_empty_filtered_title,
                        R.string.tasks_empty_filtered_message, R.string.tasks_clear_filters,
                        v -> viewModel.clearFilters());
            } else if (state.query.tab == TaskTab.TODAY && state.query.day != null) {
                binding.emptyState.show(R.drawable.ic_check, R.string.tasks_empty_day_title,
                        R.string.tasks_empty_day_message, 0, null);
            } else {
                binding.emptyState.show(R.drawable.ic_check, TaskUi.emptyTitle(state.query.tab),
                        TaskUi.emptyMessage(state.query.tab), 0, null);
            }
        }
    }

    /** The week strip belongs to the Today tab, where it chooses which day the list shows. */
    private void renderWeek(@NonNull TasksUiState state) {
        binding.weekRow.setVisibility(state.query.tab == TaskTab.TODAY && !state.query.isSearching()
                ? View.VISIBLE : View.GONE);
        List<WeekStripView.Day> days = new ArrayList<>(state.week.size());
        for (WeekDays.Day day : state.week) {
            days.add(new WeekStripView.Day(day.date, day.openTasks, day.selected, day.today));
        }
        binding.weekStrip.setDays(days);
    }

    /** Removable chips for the active category / status filters. */
    private void renderActiveFilters(@NonNull TasksUiState state) {
        binding.activeFilters.removeAllViews();
        TaskQuery query = state.query;
        LayoutInflater inflater = getLayoutInflater();
        if (query.categoryId != TaskQuery.ANY_CATEGORY) {
            for (TaskCategoryEntity category : state.categories) {
                if (category.id == query.categoryId) {
                    addFilterChip(inflater, category.name,
                            () -> viewModel.setCategory(TaskQuery.ANY_CATEGORY));
                }
            }
        }
        if (query.status != null) {
            addFilterChip(inflater, getString(TaskUi.statusLabel(query.status)), () -> viewModel.setStatus(null));
        }
        binding.activeFiltersScroll.setVisibility(query.hasActiveFilters() ? View.VISIBLE : View.GONE);
    }

    private void addFilterChip(LayoutInflater inflater, String text, Runnable onRemove) {
        Chip chip = (Chip) inflater.inflate(R.layout.item_choice_chip, binding.activeFilters, false);
        chip.setText(text);
        chip.setCheckable(false);
        chip.setCloseIconVisible(true);
        chip.setCloseIconContentDescription(getString(R.string.tasks_remove_filter, text));
        chip.setOnCloseIconClickListener(v -> onRemove.run());
        binding.activeFilters.addView(chip);
    }

    private static TaskTab tabFor(int buttonId) {
        if (buttonId == R.id.tab_upcoming) return TaskTab.UPCOMING;
        if (buttonId == R.id.tab_overdue) return TaskTab.OVERDUE;
        if (buttonId == R.id.tab_all) return TaskTab.ALL;
        return TaskTab.TODAY;
    }

    private static int buttonFor(TaskTab tab) {
        switch (tab) {
            case UPCOMING: return R.id.tab_upcoming;
            case OVERDUE: return R.id.tab_overdue;
            case ALL: return R.id.tab_all;
            default: return R.id.tab_today;
        }
    }

    private void openEditor(long taskId) {
        Bundle args = new Bundle();
        args.putLong("taskId", taskId);
        NavHostFragment.findNavController(this).navigate(R.id.taskEditorFragment, args);
    }

    @Override
    public void onTaskClicked(@NonNull TaskEntity task) {
        openEditor(task.id);
    }

    @Override
    public void onToggleCompleted(@NonNull TaskEntity task) {
        viewModel.toggleCompleted(task);
    }

    /** Permanent deletion is always confirmed first. */
    @Override
    public void onDeleteRequested(@NonNull TaskEntity task) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.task_delete_title)
                .setMessage(getString(R.string.task_delete_message, task.title))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> viewModel.deleteTask(task.id))
                .show();
    }

    @Override
    public void onDestroyView() {
        binding.taskList.setAdapter(null);
        binding = null;
        super.onDestroyView();
    }
}
