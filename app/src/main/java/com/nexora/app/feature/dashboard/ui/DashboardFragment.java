package com.nexora.app.feature.dashboard.ui;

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
import com.nexora.app.core.time.DateFormats;
import com.nexora.app.databinding.FragmentDashboardBinding;
import com.nexora.app.databinding.ItemUpNextBinding;
import com.nexora.app.di.ViewModelFactory;
import com.nexora.app.feature.finance.ui.FinanceUi;
import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.domain.TaskStatsCalculator;
import com.nexora.app.feature.tasks.ui.TaskUi;

import java.time.LocalDate;

/** Home screen: today's tasks, habits, the month's finances, what is up next, and quick actions. */
public class DashboardFragment extends Fragment {

    private FragmentDashboardBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        DashboardViewModel viewModel = new ViewModelProvider(this,
                new ViewModelFactory(NexoraApp.container(requireContext()))).get(DashboardViewModel.class);
        binding.buttonSettings.setOnClickListener(v -> navigateTo(R.id.settingsFragment));
        binding.buttonAddTask.setOnClickListener(v -> openEditor(0L));
        binding.buttonAddTransaction.setOnClickListener(v -> openTransactionEditor());
        binding.buttonViewHabits.setOnClickListener(v -> navigateTo(R.id.habitsFragment));
        binding.cardHabits.setOnClickListener(v -> navigateTo(R.id.habitsFragment));
        binding.cardFinance.setOnClickListener(v -> navigateTo(R.id.financeFragment));
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
    }

    private void render(@NonNull DashboardViewModel.State state) {
        LocalDate today = state.today;
        binding.date.setText(DateFormats.longDate(today));
        binding.greeting.setText(state.name.isEmpty()
                ? getString(R.string.dashboard_greeting)
                : getString(R.string.dashboard_greeting_name, state.name));
        renderProductivity(state);

        TaskStatsCalculator.Summary s = state.tasks;
        binding.tileTotal.set(getString(R.string.stat_total), String.valueOf(s.total));
        binding.tileCompleted.set(getString(R.string.stat_completed), String.valueOf(s.completed));
        binding.tilePending.set(getString(R.string.stat_pending), String.valueOf(s.pending));
        binding.tileOverdue.set(getString(R.string.stat_overdue), String.valueOf(s.overdue));
        binding.tileOverdue.setValueColor(TaskUi.themeColor(requireContext(),
                s.overdue > 0 ? androidx.appcompat.R.attr.colorError : com.google.android.material.R.attr.colorOnSurface));

        int rate = s.completionRate();
        binding.tasksProgress.setProgress(rate);
        binding.tasksProgressText.setText(s.total == 0
                ? getString(R.string.dashboard_tasks_none_today)
                : getString(R.string.dashboard_tasks_progress, s.completed, s.total, rate));

        renderHabits(state);
        renderFinance(state);
        renderUpNext(state);
    }

    private void renderProductivity(@NonNull DashboardViewModel.State state) {
        binding.productivityRing.setPercent(state.productivity);
        binding.productivityRing.setContentDescription(getString(R.string.dashboard_productivity_description,
                state.productivity == null ? getString(R.string.dashboard_productivity_unknown)
                        : binding.productivityRing.label()));
        binding.productivityDetail.setText(state.productivity == null
                ? getString(R.string.dashboard_productivity_none)
                : getString(R.string.dashboard_productivity_detail, state.tasks.completed, state.tasks.total,
                        state.habits.doneToday, state.habits.dueToday));
    }

    private void renderHabits(@NonNull DashboardViewModel.State state) {
        boolean any = state.habits.dueToday > 0;
        binding.habitsText.setText(any
                ? getResources().getQuantityString(R.plurals.habits_summary, state.habits.dueToday,
                        state.habits.doneToday, state.habits.dueToday)
                : getString(R.string.dashboard_habits_none));
        binding.habitsProgress.setVisibility(any ? View.VISIBLE : View.GONE);
        binding.habitsProgress.setProgress(state.habits.percent());
    }

    private void renderFinance(@NonNull DashboardViewModel.State state) {
        binding.financeBalance.setAmount(state.balanceMinor);
        if (!state.hasAnyTransactions) {
            binding.financeText.setText(R.string.dashboard_finance_empty);
            return;
        }
        binding.financeText.setText(getString(R.string.dashboard_finance_summary,
                FinanceUi.money(state.month.incomeMinor), FinanceUi.money(state.month.expensesMinor)));
    }

    private void renderUpNext(@NonNull DashboardViewModel.State state) {
        binding.upNextList.removeAllViews();
        boolean empty = state.upNext.isEmpty();
        binding.upNextEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            binding.upNextEmpty.show(R.drawable.ic_check, R.string.dashboard_up_next_empty_title,
                    R.string.dashboard_up_next_empty_message, 0, null);
            return;
        }
        LayoutInflater inflater = getLayoutInflater();
        for (TaskEntity task : state.upNext) {
            ItemUpNextBinding row = ItemUpNextBinding.inflate(inflater, binding.upNextList, false);
            row.upNextTitle.setText(task.title);
            StringBuilder meta = new StringBuilder();
            if (task.dueDate != null) {
                meta.append(DateFormats.dayLabel(requireContext(), LocalDate.ofEpochDay(task.dueDate), state.today));
            }
            if (task.startTime != null) {
                meta.append(" · ").append(DateFormats.time(requireContext(), task.startTime));
            }
            meta.append(" · ").append(getString(TaskUi.priorityLabel(task.priority)));
            row.upNextMeta.setText(meta);
            row.upNextRow.setOnClickListener(v -> openEditor(task.id));
            binding.upNextList.addView(row.getRoot());
        }
    }

    private void openTransactionEditor() {
        Bundle args = new Bundle();
        args.putLong("transactionId", 0L);
        args.putString("type", "EXPENSE");
        NavHostFragment.findNavController(this).navigate(R.id.transactionEditorFragment, args);
    }

    private void navigateTo(int destination) {
        NavHostFragment.findNavController(this).navigate(destination);
    }

    private void openEditor(long taskId) {
        Bundle args = new Bundle();
        args.putLong("taskId", taskId);
        NavHostFragment.findNavController(this).navigate(R.id.taskEditorFragment, args);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
