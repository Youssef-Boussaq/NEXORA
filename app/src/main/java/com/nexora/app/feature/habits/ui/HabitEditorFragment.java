package com.nexora.app.feature.habits.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.Manifest;
import android.os.Build;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import com.nexora.app.core.notification.ReminderPermissions;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.chip.Chip;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.core.time.DateFormats;
import com.nexora.app.core.ui.ChipUtils;
import com.nexora.app.databinding.FragmentHabitEditorBinding;
import com.nexora.app.di.ViewModelFactory;
import com.nexora.app.feature.habits.domain.HabitCategory;
import com.nexora.app.feature.habits.domain.HabitFrequency;
import com.nexora.app.feature.habits.domain.HabitSchedule;
import com.nexora.app.feature.habits.domain.HabitValidationResult;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/** Create or edit a habit. All state lives in {@link HabitEditorViewModel}; this class only draws it. */
public class HabitEditorFragment extends Fragment {

    /** Tags of the start-date chips. */
    private enum StartChoice { TODAY, PICK }

    private FragmentHabitEditorBinding binding;
    private HabitEditorViewModel viewModel;
    private boolean rendering;
    private HabitForm lastForm;

    private final ActivityResultLauncher<String> notificationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted && binding != null) {
                    Snackbar.make(binding.getRoot(), R.string.reminder_notifications_off, Snackbar.LENGTH_LONG).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHabitEditorBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(NexoraApp.container(requireContext())))
                .get(HabitEditorViewModel.class);
        viewModel.start(requireArguments().getLong("habitId", 0L));

        binding.toolbar.inflateMenu(R.menu.habit_editor_toolbar);
        binding.toolbar.setNavigationOnClickListener(v -> close());
        binding.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_archive) {
                viewModel.toggleArchived();
                return true;
            }
            if (item.getItemId() == R.id.action_delete) {
                confirmDelete();
                return true;
            }
            return false;
        });

        buildChips();
        bindInputs();

        viewModel.isEditing().observe(getViewLifecycleOwner(), editing -> {
            binding.toolbar.setTitle(editing ? R.string.habit_editor_edit_title : R.string.habit_editor_new_title);
            binding.toolbar.getMenu().findItem(R.id.action_archive).setVisible(editing);
            binding.toolbar.getMenu().findItem(R.id.action_delete).setVisible(editing);
        });
        viewModel.isArchived().observe(getViewLifecycleOwner(), archived ->
                binding.toolbar.getMenu().findItem(R.id.action_archive).setTitle(
                        archived ? R.string.action_restore : R.string.action_archive));
        viewModel.getForm().observe(getViewLifecycleOwner(), this::render);
        viewModel.getErrors().observe(getViewLifecycleOwner(), this::renderErrors);
        viewModel.getCloseEvents().observe(getViewLifecycleOwner(), event -> {
            if (event.getContentIfNotHandled() != null) {
                close();
            }
        });
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            Integer message = event.getContentIfNotHandled();
            if (message != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void buildChips() {
        LayoutInflater inflater = getLayoutInflater();
        for (HabitCategory category : HabitCategory.values()) {
            ChipUtils.add(binding.groupCategory, inflater, getString(HabitUi.categoryLabel(category)), category);
        }
        for (HabitFrequency frequency : HabitFrequency.values()) {
            ChipUtils.add(binding.groupFrequency, inflater, getString(HabitUi.frequencyLabel(frequency)), frequency);
        }
        for (DayOfWeek day : DayOfWeek.values()) {
            Chip chip = ChipUtils.add(binding.groupDays, inflater,
                    day.getDisplayName(TextStyle.SHORT, Locale.getDefault()), HabitSchedule.dayBit(day));
            chip.setContentDescription(day.getDisplayName(TextStyle.FULL, Locale.getDefault()));
        }
        ChipUtils.add(binding.groupStart, inflater, getString(R.string.date_today), StartChoice.TODAY);
        ChipUtils.add(binding.groupStart, inflater, getString(R.string.due_pick), StartChoice.PICK)
                .setOnClickListener(v -> showDatePicker());
    }

    private void bindInputs() {
        binding.inputName.addTextChangedListener(new SimpleWatcher(text -> {
            if (!rendering) viewModel.setName(text);
        }));
        binding.inputDescription.addTextChangedListener(new SimpleWatcher(text -> {
            if (!rendering) viewModel.setDescription(text);
        }));
        binding.inputInterval.addTextChangedListener(new SimpleWatcher(text -> {
            if (!rendering) viewModel.setIntervalDays(parseInt(text));
        }));
        binding.inputTarget.addTextChangedListener(new SimpleWatcher(text -> {
            if (!rendering) viewModel.setTargetCount(parseInt(text));
        }));
        binding.inputUnit.addTextChangedListener(new SimpleWatcher(text -> {
            if (!rendering) viewModel.setTargetUnit(text);
        }));

        binding.groupCategory.setOnCheckedStateChangeListener((group, ids) -> {
            Object tag = ChipUtils.checkedTag(group);
            if (!rendering && tag instanceof HabitCategory) viewModel.setCategory((HabitCategory) tag);
        });
        binding.groupFrequency.setOnCheckedStateChangeListener((group, ids) -> {
            Object tag = ChipUtils.checkedTag(group);
            if (!rendering && tag instanceof HabitFrequency) viewModel.setFrequency((HabitFrequency) tag);
        });
        binding.groupDays.setOnCheckedStateChangeListener((group, ids) -> {
            if (rendering) return;
            int mask = 0;
            for (int i = 0; i < group.getChildCount(); i++) {
                Chip chip = (Chip) group.getChildAt(i);
                if (chip.isChecked()) mask |= (Integer) chip.getTag();
            }
            viewModel.setDaysMask(mask);
        });
        binding.groupStart.setOnCheckedStateChangeListener((group, ids) -> {
            Object tag = ChipUtils.checkedTag(group);
            if (!rendering && tag == StartChoice.TODAY) viewModel.setStartDate((int) viewModel.today().toEpochDay());
        });
        binding.switchTarget.setOnCheckedChangeListener((button, checked) -> {
            if (!rendering) viewModel.setTargetEnabled(checked);
        });
        binding.switchReminder.setOnCheckedChangeListener((button, checked) -> {
            if (rendering) return;
            viewModel.setReminderEnabled(checked);
            if (checked) askForNotificationPermission();
        });
        binding.buttonReminderTime.setOnClickListener(v -> showReminderTimePicker());
        binding.buttonSave.setOnClickListener(v -> viewModel.save());
    }

    private void askForNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && !ReminderPermissions.canPostNotifications(requireContext())) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void showReminderTimePicker() {
        int minutes = lastForm == null ? 20 * 60 : lastForm.reminderTime;
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(android.text.format.DateFormat.is24HourFormat(requireContext())
                        ? TimeFormat.CLOCK_24H : TimeFormat.CLOCK_12H)
                .setHour(minutes / 60)
                .setMinute(minutes % 60)
                .setTitleText(R.string.habit_reminder_time)
                .build();
        picker.addOnPositiveButtonClickListener(v -> viewModel.setReminderTime(picker.getHour() * 60 + picker.getMinute()));
        picker.show(getChildFragmentManager(), "habit_reminder_time");
    }

    private void render(@NonNull HabitForm form) {
        lastForm = form;
        rendering = true;
        setTextIfChanged(binding.inputName, form.name);
        setTextIfChanged(binding.inputDescription, form.description);
        setTextIfChanged(binding.inputUnit, form.targetUnit);
        setNumberIfChanged(binding.inputInterval, form.intervalDays);
        setNumberIfChanged(binding.inputTarget, form.targetCount);
        ChipUtils.check(binding.groupCategory, form.category);
        ChipUtils.check(binding.groupFrequency, form.frequency);

        boolean weekly = form.frequency == HabitFrequency.WEEKLY_DAYS;
        binding.groupDays.setVisibility(weekly ? View.VISIBLE : View.GONE);
        for (int i = 0; i < binding.groupDays.getChildCount(); i++) {
            Chip chip = (Chip) binding.groupDays.getChildAt(i);
            chip.setChecked((form.daysMask & (Integer) chip.getTag()) != 0);
        }
        binding.layoutInterval.setVisibility(form.frequency == HabitFrequency.INTERVAL ? View.VISIBLE : View.GONE);

        binding.switchTarget.setChecked(form.targetEnabled);
        binding.targetRow.setVisibility(form.targetEnabled ? View.VISIBLE : View.GONE);
        renderStartDate(form);
        binding.switchReminder.setChecked(form.reminderEnabled);
        binding.buttonReminderTime.setVisibility(form.reminderEnabled ? View.VISIBLE : View.GONE);
        binding.reminderHelp.setVisibility(form.reminderEnabled ? View.VISIBLE : View.GONE);
        binding.buttonReminderTime.setText(DateFormats.time(requireContext(), form.reminderTime));
        rendering = false;
    }

    private void renderStartDate(@NonNull HabitForm form) {
        LocalDate today = viewModel.today();
        boolean isToday = form.startDate == today.toEpochDay();
        for (int i = 0; i < binding.groupStart.getChildCount(); i++) {
            Chip chip = (Chip) binding.groupStart.getChildAt(i);
            if (chip.getTag() == StartChoice.PICK) {
                chip.setText(isToday ? getString(R.string.due_pick)
                        : DateFormats.fullDate(requireContext(), LocalDate.ofEpochDay(form.startDate), today));
            }
        }
        ChipUtils.check(binding.groupStart, isToday ? StartChoice.TODAY : StartChoice.PICK);
    }

    private void renderErrors(@NonNull HabitValidationResult errors) {
        binding.layoutName.setError(errors.name == null ? null : getString(
                errors.name == HabitValidationResult.NameError.REQUIRED
                        ? R.string.error_habit_name_required : R.string.error_habit_name_too_long));
        binding.layoutDescription.setError(errors.description == null ? null
                : getString(R.string.error_description_too_long));
        binding.daysHint.setVisibility(errors.schedule == HabitValidationResult.ScheduleError.NO_WEEKDAYS
                ? View.VISIBLE : View.GONE);
        binding.layoutInterval.setError(errors.schedule == HabitValidationResult.ScheduleError.INTERVAL_INVALID
                ? getString(R.string.error_habit_interval) : null);
        binding.layoutTarget.setError(errors.target == HabitValidationResult.TargetError.INVALID
                ? getString(R.string.error_habit_target) : null);
        binding.layoutUnit.setError(errors.target == HabitValidationResult.TargetError.UNIT_TOO_LONG
                ? getString(R.string.error_habit_unit) : null);
        if (errors.name != null) {
            binding.inputName.requestFocus();
        }
    }

    private void showDatePicker() {
        LocalDate base = lastForm == null ? viewModel.today() : LocalDate.ofEpochDay(lastForm.startDate);
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.field_start_date)
                .setSelection(base.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
                .build();
        picker.addOnPositiveButtonClickListener(selection -> viewModel.setStartDate(
                (int) Instant.ofEpochMilli(selection).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()));
        // Whatever happens, redraw so the chips match the form again (e.g. the dialog was cancelled).
        picker.addOnDismissListener(dialog -> {
            if (binding != null && lastForm != null) render(lastForm);
        });
        picker.show(getChildFragmentManager(), "start_date");
    }

    /** Permanent deletion is always confirmed first, and says that the history goes with it. */
    private void confirmDelete() {
        String name = lastForm == null ? "" : lastForm.name;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.habit_delete_title)
                .setMessage(getString(R.string.habit_delete_message, name))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> viewModel.delete())
                .show();
    }

    private void close() {
        NavHostFragment.findNavController(this).navigateUp();
    }

    @Nullable
    private static Integer parseInt(@NonNull String text) {
        try {
            return Integer.valueOf(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void setTextIfChanged(TextInputEditText edit, String text) {
        Editable current = edit.getText();
        if (current == null || !current.toString().equals(text)) {
            edit.setText(text);
            edit.setSelection(text.length());
        }
    }

    /** Leaves the field alone while the user is mid-edit (empty or not a number) and the form holds null. */
    private static void setNumberIfChanged(TextInputEditText edit, @Nullable Integer value) {
        Editable current = edit.getText();
        Integer shown = current == null ? null : parseInt(current.toString());
        if (!Objects.equals(shown, value) && value != null) {
            edit.setText(String.valueOf(value));
            edit.setSelection(edit.length());
        }
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    /** Text watcher that reports only the new text. */
    private static final class SimpleWatcher implements TextWatcher {
        private final Consumer<String> onChanged;

        SimpleWatcher(Consumer<String> onChanged) {
            this.onChanged = onChanged;
        }

        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

        @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }

        @Override
        public void afterTextChanged(Editable s) {
            onChanged.accept(s.toString());
        }
    }
}
