package com.nexora.app.feature.tasks.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.core.ui.ChipUtils;
import com.nexora.app.databinding.SheetTaskFilterBinding;
import com.nexora.app.di.ViewModelFactory;
import com.nexora.app.feature.tasks.data.TaskCategoryEntity;
import com.nexora.app.feature.tasks.domain.TaskQuery;
import com.nexora.app.feature.tasks.domain.TaskSort;
import com.nexora.app.feature.tasks.domain.TaskStatus;

/** Bottom sheet with the category, status and sort choices. Shares its ViewModel with {@link TasksFragment}. */
public class TaskFilterSheet extends BottomSheetDialogFragment {

    private SheetTaskFilterBinding binding;
    private TasksViewModel viewModel;
    private boolean rendering;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = SheetTaskFilterBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireParentFragment(),
                new ViewModelFactory(NexoraApp.container(requireContext()))).get(TasksViewModel.class);

        LayoutInflater inflater = getLayoutInflater();
        for (TaskStatus status : new TaskStatus[]{null, TaskStatus.PENDING, TaskStatus.IN_PROGRESS,
                TaskStatus.COMPLETED, TaskStatus.CANCELLED}) {
            ChipUtils.add(binding.filterStatus, inflater,
                    status == null ? getString(R.string.filter_any) : getString(TaskUi.statusLabel(status)),
                    status == null ? "ANY" : status);
        }
        for (TaskSort sort : TaskSort.values()) {
            ChipUtils.add(binding.filterSort, inflater, getString(TaskUi.sortLabel(sort)), sort);
        }

        binding.filterStatus.setOnCheckedStateChangeListener((group, ids) -> {
            if (rendering) return;
            Object tag = ChipUtils.checkedTag(group);
            viewModel.setStatus(tag instanceof TaskStatus ? (TaskStatus) tag : null);
        });
        binding.filterSort.setOnCheckedStateChangeListener((group, ids) -> {
            if (rendering) return;
            Object tag = ChipUtils.checkedTag(group);
            if (tag instanceof TaskSort) viewModel.setSort((TaskSort) tag);
        });
        binding.filterCategory.setOnCheckedStateChangeListener((group, ids) -> {
            if (rendering) return;
            Object tag = ChipUtils.checkedTag(group);
            if (tag instanceof Long) viewModel.setCategory((Long) tag);
        });
        binding.filterClear.setOnClickListener(v -> viewModel.clearFilters());

        viewModel.getState().observe(getViewLifecycleOwner(), state -> {
            rendering = true;
            // Categories are created once; they only change if the list of categories itself changes.
            if (binding.filterCategory.getChildCount() != state.categories.size() + 1) {
                binding.filterCategory.removeAllViews();
                ChipUtils.add(binding.filterCategory, inflater, getString(R.string.filter_any), TaskQuery.ANY_CATEGORY);
                for (TaskCategoryEntity category : state.categories) {
                    ChipUtils.add(binding.filterCategory, inflater, category.name, category.id);
                }
            }
            ChipUtils.check(binding.filterCategory, state.query.categoryId);
            ChipUtils.check(binding.filterStatus, state.query.status == null ? "ANY" : state.query.status);
            ChipUtils.check(binding.filterSort, state.query.sort);
            rendering = false;
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
