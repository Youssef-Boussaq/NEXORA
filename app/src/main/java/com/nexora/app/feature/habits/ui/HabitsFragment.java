package com.nexora.app.feature.habits.ui;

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

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.databinding.DialogHabitTextBinding;
import com.nexora.app.databinding.FragmentHabitsBinding;
import com.nexora.app.di.ViewModelFactory;
import com.nexora.app.feature.habits.domain.HabitRowModel;

/** The habits tab: today's progress, one card per habit with a check button, archive and delete. */
public class HabitsFragment extends Fragment implements HabitListAdapter.Listener {

    private FragmentHabitsBinding binding;
    private HabitsViewModel viewModel;
    private HabitListAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHabitsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(NexoraApp.container(requireContext())))
                .get(HabitsViewModel.class);

        adapter = new HabitListAdapter(this);
        binding.habitList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.habitList.setAdapter(adapter);
        binding.habitList.setItemAnimator(null);

        binding.toolbar.inflateMenu(R.menu.habits_toolbar);
        binding.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_show_archived) {
                viewModel.toggleShowArchived();
                return true;
            }
            return false;
        });
        binding.fabAddHabit.setOnClickListener(v -> openEditor(0L));

        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            Integer message = event.getContentIfNotHandled();
            if (message != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT)
                        .setAnchorView(binding.fabAddHabit)
                        .show();
            }
        });
    }

    private void render(@NonNull HabitsUiState state) {
        adapter.submit(state.items, state.today);
        binding.toolbar.getMenu().findItem(R.id.action_show_archived).setChecked(state.showArchived);

        boolean hasDue = state.summary.dueToday > 0;
        binding.summaryBlock.setVisibility(hasDue ? View.VISIBLE : View.GONE);
        if (hasDue) {
            binding.summaryText.setText(getResources().getQuantityString(R.plurals.habits_summary,
                    state.summary.dueToday, state.summary.doneToday, state.summary.dueToday));
            binding.summaryProgress.setProgress(state.summary.percent());
        }

        boolean empty = state.items.isEmpty();
        binding.habitList.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            if (!state.hasAnyHabits) {
                binding.emptyState.show(R.drawable.ic_trending_up, R.string.habits_empty_first_title,
                        R.string.habits_empty_first_message, R.string.habits_add, v -> openEditor(0L));
            } else {
                binding.emptyState.show(R.drawable.ic_check, R.string.habits_empty_none_due_title,
                        R.string.habits_empty_none_due_message, 0, null);
            }
        }
    }

    private void openEditor(long habitId) {
        Bundle args = new Bundle();
        args.putLong("habitId", habitId);
        NavHostFragment.findNavController(this).navigate(R.id.habitEditorFragment, args);
    }

    @Override
    public void onHabitClicked(@NonNull HabitRowModel row) {
        Bundle args = new Bundle();
        args.putLong("habitId", row.habit.id);
        NavHostFragment.findNavController(this).navigate(R.id.habitDetailFragment, args);
    }

    @Override
    public void onCheckLongPressed(@NonNull HabitRowModel row) {
        DialogHabitTextBinding dialog = DialogHabitTextBinding.inflate(getLayoutInflater());
        dialog.dialogMessage.setText(getString(R.string.habit_add_amount_message, row.todayCount,
                row.habit.targetCount, row.habit.targetUnit.isEmpty() ? "" : row.habit.targetUnit).trim());
        dialog.layoutInput.setHint(R.string.habit_amount_hint);
        dialog.inputValue.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        dialog.inputValue.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4)});
        androidx.appcompat.app.AlertDialog shown = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(row.habit.name)
                .setView(dialog.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.habit_amount_add, null)
                .create();
        shown.setOnShowListener(d -> shown.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    int amount;
                    try {
                        amount = Integer.parseInt(String.valueOf(dialog.inputValue.getText()).trim());
                    } catch (NumberFormatException notANumber) {
                        amount = 0;
                    }
                    if (amount < 1) {
                        dialog.layoutInput.setError(getString(R.string.habit_amount_invalid));
                        return;
                    }
                    viewModel.addAmount(row, amount);
                    shown.dismiss();
                }));
        shown.show();
    }

    @Override
    public void onCheckTapped(@NonNull HabitRowModel row) {
        viewModel.onCheckTapped(row);
    }

    @Override
    public void onEditRequested(@NonNull HabitRowModel row) {
        openEditor(row.habit.id);
    }

    @Override
    public void onArchiveToggleRequested(@NonNull HabitRowModel row) {
        viewModel.setArchived(row.habit.id, !row.habit.isArchived);
    }

    /** Permanent deletion is always confirmed first, and says that the history goes with it. */
    @Override
    public void onDeleteRequested(@NonNull HabitRowModel row) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.habit_delete_title)
                .setMessage(getString(R.string.habit_delete_message, row.habit.name))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> viewModel.deleteHabit(row.habit.id))
                .show();
    }

    @Override
    public void onDestroyView() {
        binding.habitList.setAdapter(null);
        binding = null;
        super.onDestroyView();
    }
}
