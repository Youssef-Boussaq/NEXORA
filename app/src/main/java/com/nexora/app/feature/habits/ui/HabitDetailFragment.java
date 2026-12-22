package com.nexora.app.feature.habits.ui;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.nexora.app.core.time.DateFormats;
import com.nexora.app.databinding.DialogHabitTextBinding;
import com.nexora.app.feature.habits.domain.DayState;
import com.nexora.app.feature.habits.domain.HabitRules;
import com.nexora.app.feature.habits.domain.YearHeatmap;
import java.time.LocalDate;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.GridLayoutManager;

import com.google.android.material.snackbar.Snackbar;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.databinding.FragmentHabitDetailBinding;
import com.nexora.app.di.ViewModelFactory;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.habits.domain.HabitStatsCalculator;

import java.time.DayOfWeek;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

/** Streaks, weekly and monthly performance and a month calendar for one habit. */
public class HabitDetailFragment extends Fragment {

    private FragmentHabitDetailBinding binding;
    private HabitDetailViewModel viewModel;
    private CalendarDayAdapter calendarAdapter;
    private HabitDetailViewModel.State latest;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHabitDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        long habitId = requireArguments().getLong("habitId", 0L);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(NexoraApp.container(requireContext())))
                .get(HabitDetailViewModel.class);
        viewModel.start(habitId);

        binding.toolbar.inflateMenu(R.menu.habit_detail_toolbar);
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_edit) {
                Bundle args = new Bundle();
                args.putLong("habitId", habitId);
                NavHostFragment.findNavController(this).navigate(R.id.habitEditorFragment, args);
                return true;
            }
            return false;
        });

        buildWeekdayHeader();
        calendarAdapter = new CalendarDayAdapter(new CalendarDayAdapter.OnDayClickListener() {
            @Override
            public void onDayClicked(@NonNull HabitStatsCalculator.CalendarCell cell) {
                if (latest != null && latest.habit != null && cell.date != null) {
                    viewModel.onDayTapped(cell.date, latest.habit, cell.count);
                }
            }

            @Override
            public void onDayLongClicked(@NonNull HabitStatsCalculator.CalendarCell cell) {
                if (cell.date != null) showNoteDialog(cell.date, cell.count);
            }
        });
        binding.calendar.setLayoutManager(new GridLayoutManager(requireContext(), 7));
        binding.calendar.setAdapter(calendarAdapter);
        binding.calendar.setItemAnimator(null);
        binding.buttonPreviousMonth.setOnClickListener(v -> viewModel.showPreviousMonth());
        binding.buttonNextMonth.setOnClickListener(v -> viewModel.showNextMonth());

        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            Integer message = event.getContentIfNotHandled();
            if (message != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT).show();
            }
        });
    }

    private void render(@NonNull HabitDetailViewModel.State state) {
        HabitEntity habit = state.habit;
        if (habit == null) { // deleted while open
            NavHostFragment.findNavController(this).navigateUp();
            return;
        }
        latest = state;
        binding.toolbar.setTitle("");
        binding.habitName.setText(habit.name);
        binding.habitMeta.setText(HabitUi.metaLine(requireContext(), habit));
        binding.habitDescription.setText(habit.description);
        binding.habitDescription.setVisibility(habit.description.isEmpty() ? View.GONE : View.VISIBLE);

        HabitStatsCalculator.Stats s = state.stats;
        binding.tileCurrent.set(getString(R.string.habit_stat_current), String.valueOf(s.currentStreak));
        binding.tileBest.set(getString(R.string.habit_stat_best), String.valueOf(s.bestStreak));
        binding.tileTotal.set(getString(R.string.habit_stat_total), String.valueOf(s.totalCompletions));
        binding.tileRate.set(getString(R.string.habit_stat_rate), getString(R.string.percent, s.completionRate()));

        binding.weekSummary.setText(getString(R.string.habit_progress_summary, state.week.done, state.week.due));
        binding.weekDots.setDays(state.lastSevenDays, HabitUi.weekLabels(state.today));
        binding.weekDots.setContentDescription(weekDescription(state));

        binding.monthTitle.setText(DateTimeFormatter.ofPattern("LLLL yyyy", Locale.getDefault()).format(state.month));
        binding.monthSummary.setText(getString(R.string.habit_progress_summary,
                state.monthProgress.done, state.monthProgress.due));
        binding.monthProgress.setProgress(state.monthProgress.percent());
        binding.buttonPreviousMonth.setEnabled(state.canGoPrevious);
        binding.buttonPreviousMonth.setAlpha(state.canGoPrevious ? 1f : 0.35f);
        binding.buttonNextMonth.setEnabled(state.canGoNext);
        binding.buttonNextMonth.setAlpha(state.canGoNext ? 1f : 0.35f);
        calendarAdapter.submit(state.cells);
        binding.yearHeatmap.setGrid(state.year);
        binding.yearHeatmap.setContentDescription(yearDescription(state));
        binding.notesList.setText(notesText(state));
    }

    /** One spoken sentence for the seven-dot strip, e.g. "Last 7 days: Mon done, Tue missed, …". */
    private String weekDescription(HabitDetailViewModel.State state) {
        StringBuilder sb = new StringBuilder(getString(R.string.habit_week_title)).append(": ");
        for (int i = 0; i < state.lastSevenDays.size(); i++) {
            String day = state.today.minusDays(6 - i).getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.getDefault());
            sb.append(day).append(' ').append(getString(HabitUi.dayStateDescription(state.lastSevenDays.get(i))));
            sb.append(i < state.lastSevenDays.size() - 1 ? ", " : ".");
        }
        return sb.toString();
    }

    private String yearDescription(@NonNull HabitDetailViewModel.State state) {
        int done = 0;
        int due = 0;
        for (YearHeatmap.Cell[] week : state.year) {
            for (YearHeatmap.Cell cell : week) {
                if (cell.state == DayState.DONE) {
                    done++;
                    due++;
                } else if (cell.state == DayState.PARTIAL || cell.state == DayState.MISSED) {
                    due++;
                }
            }
        }
        return getString(R.string.habit_year_description, done, due);
    }

    /** The latest notes, newest first, one per line. */
    private String notesText(@NonNull HabitDetailViewModel.State state) {
        if (state.notes.isEmpty()) {
            return getString(R.string.habit_notes_empty);
        }
        java.util.List<Integer> days = new java.util.ArrayList<>(state.notes.keySet());
        java.util.Collections.sort(days, java.util.Collections.reverseOrder());
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < Math.min(10, days.size()); i++) {
            if (i > 0) text.append('\n');
            text.append(DateFormats.fullDate(requireContext(), LocalDate.ofEpochDay(days.get(i)), state.today))
                    .append(": ").append(state.notes.get(days.get(i)));
        }
        return text.toString();
    }

    /** Press and hold a day: write or change its note (only days with progress have one). */
    private void showNoteDialog(@NonNull LocalDate date, int count) {
        if (count <= 0) {
            viewModel.saveNote(date, count, ""); // tells the user to mark the day first
            return;
        }
        DialogHabitTextBinding dialog = DialogHabitTextBinding.inflate(getLayoutInflater());
        dialog.dialogMessage.setVisibility(View.GONE);
        dialog.layoutInput.setHint(R.string.habit_note_hint);
        dialog.inputValue.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        dialog.inputValue.setFilters(new android.text.InputFilter[]{
                new android.text.InputFilter.LengthFilter(HabitRules.MAX_NOTE_LENGTH)});
        String existing = latest == null ? null : latest.notes.get((int) date.toEpochDay());
        dialog.inputValue.setText(existing == null ? "" : existing);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.habit_note_title,
                        DateFormats.fullDate(requireContext(), date, latest == null ? date : latest.today)))
                .setView(dialog.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, (d, which) ->
                        viewModel.saveNote(date, count, String.valueOf(dialog.inputValue.getText())))
                .show();
    }

    /** The Monday-first weekday letters above the calendar grid. */
    private void buildWeekdayHeader() {
        binding.weekdayHeader.removeAllViews();
        for (DayOfWeek day : DayOfWeek.values()) {
            TextView letter = new TextView(requireContext());
            letter.setLayoutParams(new android.widget.LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            letter.setGravity(Gravity.CENTER);
            letter.setText(day.getDisplayName(TextStyle.NARROW, Locale.getDefault()));
            letter.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelMedium);
            binding.weekdayHeader.addView(letter);
        }
    }

    @Override
    public void onDestroyView() {
        binding.calendar.setAdapter(null);
        binding = null;
        super.onDestroyView();
    }
}
