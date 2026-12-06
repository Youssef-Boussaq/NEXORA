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

import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.databinding.FragmentTaskInsightsBinding;
import com.nexora.app.di.ViewModelFactory;
import com.nexora.app.feature.tasks.domain.TaskStatsCalculator;

import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Task statistics: totals, completion rate and the last seven days. */
public class TaskInsightsFragment extends Fragment {

    private FragmentTaskInsightsBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTaskInsightsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        TaskInsightsViewModel viewModel = new ViewModelProvider(this,
                new ViewModelFactory(NexoraApp.container(requireContext()))).get(TaskInsightsViewModel.class);
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
    }

    private void render(@NonNull TaskInsightsViewModel.State state) {
        TaskStatsCalculator.Summary s = state.summary;
        binding.tileTotal.set(getString(R.string.stat_total), String.valueOf(s.total));
        binding.tileCompleted.set(getString(R.string.stat_completed), String.valueOf(s.completed));
        binding.tilePending.set(getString(R.string.stat_pending), String.valueOf(s.pending));
        binding.tileOverdue.set(getString(R.string.stat_overdue), String.valueOf(s.overdue));
        binding.tileOverdue.setValueColor(s.overdue > 0
                ? TaskUi.themeColor(requireContext(), androidx.appcompat.R.attr.colorError)
                : TaskUi.themeColor(requireContext(), com.google.android.material.R.attr.colorOnSurface));

        int rate = s.completionRate();
        binding.textRate.setText(getString(R.string.percent, rate));
        binding.progressRate.setProgress(rate);

        List<String> labels = new ArrayList<>();
        List<Integer> due = new ArrayList<>();
        List<Integer> done = new ArrayList<>();
        StringBuilder summary = new StringBuilder(getString(R.string.insights_weekly_title)).append(": ");
        for (TaskStatsCalculator.DayStat day : state.week) {
            String name = day.date.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.getDefault());
            labels.add(name);
            due.add(day.due);
            done.add(day.completed);
            summary.append(getString(R.string.insights_day_summary, name, day.completed, day.due)).append(' ');
        }
        binding.chartWeek.setData(labels, due, done);
        binding.chartWeek.setContentDescription(summary.toString().trim());
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
