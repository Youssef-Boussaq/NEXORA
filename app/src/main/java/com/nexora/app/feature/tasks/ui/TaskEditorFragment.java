package com.nexora.app.feature.tasks.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.chip.Chip;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.core.notification.ReminderPermissions;
import com.nexora.app.core.time.DateFormats;
import com.nexora.app.core.ui.ChipUtils;
import com.nexora.app.databinding.FragmentTaskEditorBinding;
import com.nexora.app.databinding.ItemSubtaskEditBinding;
import com.nexora.app.di.ViewModelFactory;
import com.nexora.app.feature.tasks.data.TaskCategoryEntity;
import com.nexora.app.feature.tasks.domain.RecurrenceType;
import com.nexora.app.feature.tasks.domain.ReminderOffset;
import com.nexora.app.feature.tasks.domain.TaskTags;
import com.nexora.app.feature.tasks.domain.TaskValidator;
import com.nexora.app.feature.tasks.domain.TaskPriority;
import com.nexora.app.feature.tasks.domain.TaskStatus;
import com.nexora.app.feature.tasks.domain.TaskValidationResult;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

/** Create or edit a task. All state lives in {@link TaskEditorViewModel}; this class only draws it. */
public class TaskEditorFragment extends Fragment {

    /** Tags of the quick date chips. */
    private enum DueChoice { NONE, TODAY, TOMORROW, NEXT_WEEK, PICK }

    private FragmentTaskEditorBinding binding;
    private TaskEditorViewModel viewModel;
    private boolean rendering;
    private boolean categoriesBuilt;
    private TaskForm lastForm;

    private final ActivityResultLauncher<String> notificationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted && binding != null) {
                    Snackbar.make(binding.getRoot(), R.string.reminder_notifications_off, Snackbar.LENGTH_LONG)
                            .setAction(R.string.action_settings, v -> openAppSettings())
                            .show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTaskEditorBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(NexoraApp.container(requireContext())))
                .get(TaskEditorViewModel.class);
        long taskId = requireArguments().getLong("taskId", 0L);
        viewModel.start(taskId);

        binding.toolbar.inflateMenu(R.menu.editor_toolbar);
        binding.toolbar.setNavigationOnClickListener(v -> close());
        binding.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_delete) {
                confirmDelete();
                return true;
            }
            return false;
        });

        buildStaticChips();
        bindInputs();

        viewModel.isEditing().observe(getViewLifecycleOwner(), editing -> {
            binding.toolbar.setTitle(editing ? R.string.task_editor_edit_title : R.string.task_editor_new_title);
            binding.toolbar.getMenu().findItem(R.id.action_delete).setVisible(editing);
            int vis = editing ? View.VISIBLE : View.GONE;
            binding.labelStatus.setVisibility(vis);
            binding.groupStatus.setVisibility(vis);
        });
        viewModel.getCategories().observe(getViewLifecycleOwner(), this::onCategories);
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

    private void buildStaticChips() {
        LayoutInflater inflater = getLayoutInflater();
        for (TaskPriority priority : TaskPriority.values()) {
            ChipUtils.add(binding.groupPriority, inflater, getString(TaskUi.priorityLabel(priority)), priority);
        }
        for (TaskStatus status : TaskStatus.values()) {
            ChipUtils.add(binding.groupStatus, inflater, getString(TaskUi.statusLabel(status)), status);
        }
        for (ReminderOffset offset : ReminderOffset.values()) {
            ChipUtils.add(binding.groupReminderOffset, inflater, getString(TaskUi.reminderOffsetLabel(offset)), offset);
        }
        for (RecurrenceType type : RecurrenceType.values()) {
            ChipUtils.add(binding.groupRecurrence, inflater, getString(TaskUi.recurrenceLabel(type)), type);
        }
        ChipUtils.add(binding.groupDue, inflater, getString(R.string.due_none), DueChoice.NONE);
        ChipUtils.add(binding.groupDue, inflater, getString(R.string.date_today), DueChoice.TODAY);
        ChipUtils.add(binding.groupDue, inflater, getString(R.string.date_tomorrow), DueChoice.TOMORROW);
        ChipUtils.add(binding.groupDue, inflater, getString(R.string.due_next_week), DueChoice.NEXT_WEEK);
        ChipUtils.add(binding.groupDue, inflater, getString(R.string.due_pick), DueChoice.PICK)
                .setOnClickListener(v -> showDatePicker());
    }

    private void bindInputs() {
        binding.inputTitle.addTextChangedListener(new SimpleWatcher(text -> {
            if (!rendering) viewModel.setTitle(text);
        }));
        binding.inputDescription.addTextChangedListener(new SimpleWatcher(text -> {
            if (!rendering) viewModel.setDescription(text);
        }));

        binding.groupPriority.setOnCheckedStateChangeListener((group, ids) -> {
            Object tag = ChipUtils.checkedTag(group);
            if (!rendering && tag instanceof TaskPriority) viewModel.setPriority((TaskPriority) tag);
        });
        binding.groupCategory.setOnCheckedStateChangeListener((group, ids) -> {
            Object tag = ChipUtils.checkedTag(group);
            if (!rendering && tag instanceof Long) viewModel.setCategory((Long) tag);
        });
        binding.groupStatus.setOnCheckedStateChangeListener((group, ids) -> {
            Object tag = ChipUtils.checkedTag(group);
            if (!rendering && tag instanceof TaskStatus) viewModel.setStatus((TaskStatus) tag);
        });
        binding.groupReminderOffset.setOnCheckedStateChangeListener((group, ids) -> {
            Object tag = ChipUtils.checkedTag(group);
            if (!rendering && tag instanceof ReminderOffset) viewModel.setReminderOffset((ReminderOffset) tag);
        });
        binding.groupDue.setOnCheckedStateChangeListener((group, ids) -> {
            Object tag = ChipUtils.checkedTag(group);
            if (rendering || !(tag instanceof DueChoice)) return;
            LocalDate today = viewModel.today();
            switch ((DueChoice) tag) {
                case NONE: viewModel.setDueDate(null); break;
                case TODAY: viewModel.setDueDate((int) today.toEpochDay()); break;
                case TOMORROW: viewModel.setDueDate((int) today.plusDays(1).toEpochDay()); break;
                case NEXT_WEEK: viewModel.setDueDate((int) today.plusWeeks(1).toEpochDay()); break;
                default: break; // PICK is handled by its click listener
            }
        });

        binding.groupRecurrence.setOnCheckedStateChangeListener((group, ids) -> {
            Object tag = ChipUtils.checkedTag(group);
            if (!rendering && tag instanceof RecurrenceType) viewModel.setRecurrence((RecurrenceType) tag);
        });
        binding.inputInterval.addTextChangedListener(new SimpleWatcher(text -> {
            if (rendering) return;
            try {
                viewModel.setRecurrenceInterval(Integer.parseInt(text.trim()));
            } catch (NumberFormatException notANumber) {
                viewModel.setRecurrenceInterval(0); // fails validation with a clear message
            }
        }));
        binding.buttonChecklistAdd.setOnClickListener(v -> addChecklistItem());
        binding.inputChecklistAdd.setOnEditorActionListener((view, action, event) -> {
            addChecklistItem();
            return true;
        });
        binding.buttonTagAdd.setOnClickListener(v -> addTag());
        binding.inputTagAdd.setOnEditorActionListener((view, action, event) -> {
            addTag();
            return true;
        });
        binding.buttonStartTime.setOnClickListener(v -> showTimePicker());
        binding.buttonClearTime.setOnClickListener(v -> viewModel.setStartTime(null));
        binding.switchReminder.setOnCheckedChangeListener((button, checked) -> {
            if (rendering) return;
            viewModel.setReminderEnabled(checked);
            if (checked) askForNotificationPermission();
        });
        binding.buttonSave.setOnClickListener(v -> viewModel.save());
    }

    private void onCategories(@NonNull List<TaskCategoryEntity> categories) {
        if (!categoriesBuilt) {
            LayoutInflater inflater = getLayoutInflater();
            for (TaskCategoryEntity category : categories) {
                ChipUtils.add(binding.groupCategory, inflater, category.name, category.id);
            }
            categoriesBuilt = !categories.isEmpty();
        }
        viewModel.onCategoriesLoaded(categories);
        if (lastForm != null) {
            render(lastForm);
        }
    }

    private void render(@NonNull TaskForm form) {
        lastForm = form;
        rendering = true;
        setTextIfChanged(binding.inputTitle, form.title);
        setTextIfChanged(binding.inputDescription, form.description);
        ChipUtils.check(binding.groupPriority, form.priority);
        ChipUtils.check(binding.groupCategory, form.categoryId);
        ChipUtils.check(binding.groupStatus, form.status);
        renderDue(form);
        renderStartTime(form);
        renderReminder(form);
        renderRecurrence(form);
        renderChecklist(form);
        renderTags(form);
        rendering = false;
    }

    private void renderRecurrence(@NonNull TaskForm form) {
        ChipUtils.check(binding.groupRecurrence, form.recurrence);
        boolean everyN = form.recurrence == RecurrenceType.EVERY_N_DAYS;
        binding.layoutInterval.setVisibility(everyN ? View.VISIBLE : View.GONE);
        if (everyN) {
            setTextIfChanged(binding.inputInterval, form.recurrenceInterval > 0 ? String.valueOf(form.recurrenceInterval) : "");
        }
    }

    private void renderChecklist(@NonNull TaskForm form) {
        binding.checklistContainer.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        for (int i = 0; i < form.checklist.size(); i++) {
            final int index = i;
            TaskForm.ChecklistItem line = form.checklist.get(i);
            ItemSubtaskEditBinding row = ItemSubtaskEditBinding.inflate(inflater, binding.checklistContainer, false);
            row.subtaskCheck.setText(line.title);
            row.subtaskCheck.setChecked(line.done);
            row.subtaskCheck.setOnClickListener(v -> viewModel.setChecklistItemDone(index, row.subtaskCheck.isChecked()));
            row.subtaskRemove.setContentDescription(getString(R.string.checklist_remove, line.title));
            row.subtaskRemove.setOnClickListener(v -> viewModel.removeChecklistItem(index));
            binding.checklistContainer.addView(row.getRoot());
        }
    }

    private void renderTags(@NonNull TaskForm form) {
        binding.groupTags.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        for (String tag : form.tags) {
            Chip chip = (Chip) inflater.inflate(R.layout.item_choice_chip, binding.groupTags, false);
            chip.setText("#" + tag);
            chip.setCheckable(false);
            chip.setCloseIconVisible(true);
            chip.setCloseIconContentDescription(getString(R.string.tag_remove, tag));
            chip.setOnCloseIconClickListener(v -> viewModel.removeTag(tag));
            binding.groupTags.addView(chip);
        }
    }

    private void addChecklistItem() {
        binding.layoutChecklistAdd.setError(null);
        String text = String.valueOf(binding.inputChecklistAdd.getText());
        if (text.trim().isEmpty()) {
            return;
        }
        if (viewModel.addChecklistItem(text)) {
            binding.inputChecklistAdd.setText("");
        } else {
            binding.layoutChecklistAdd.setError(getString(text.trim().length() > TaskValidator.MAX_TITLE_LENGTH
                    ? R.string.error_checklist_too_long : R.string.error_checklist_too_many));
        }
    }

    private void addTag() {
        binding.layoutTagAdd.setError(null);
        String text = String.valueOf(binding.inputTagAdd.getText());
        if (TaskTags.normalize(text).isEmpty()) {
            return;
        }
        TaskTags.Problem problem = viewModel.addTag(text);
        if (problem == null) {
            binding.inputTagAdd.setText("");
        } else if (problem != TaskTags.Problem.EMPTY) {
            binding.layoutTagAdd.setError(getString(problem == TaskTags.Problem.TOO_LONG ? R.string.error_tag_too_long
                    : problem == TaskTags.Problem.DUPLICATE ? R.string.error_tag_duplicate : R.string.error_tag_too_many));
        }
    }

    private void renderDue(@NonNull TaskForm form) {
        LocalDate today = viewModel.today();
        DueChoice choice;
        if (form.dueDate == null) {
            choice = DueChoice.NONE;
        } else if (form.dueDate == today.toEpochDay()) {
            choice = DueChoice.TODAY;
        } else if (form.dueDate == today.plusDays(1).toEpochDay()) {
            choice = DueChoice.TOMORROW;
        } else if (form.dueDate == today.plusWeeks(1).toEpochDay()) {
            choice = DueChoice.NEXT_WEEK;
        } else {
            choice = DueChoice.PICK;
        }
        // The "pick" chip shows the chosen date once one has been picked.
        for (int i = 0; i < binding.groupDue.getChildCount(); i++) {
            View chip = binding.groupDue.getChildAt(i);
            if (chip.getTag() == DueChoice.PICK) {
                ((com.google.android.material.chip.Chip) chip).setText(choice == DueChoice.PICK
                        ? DateFormats.fullDate(requireContext(), LocalDate.ofEpochDay(form.dueDate), today)
                        : getString(R.string.due_pick));
            }
        }
        ChipUtils.check(binding.groupDue, choice);
    }

    private void renderStartTime(@NonNull TaskForm form) {
        if (form.startTime == null) {
            binding.buttonStartTime.setText(R.string.start_time_add);
            binding.buttonClearTime.setVisibility(View.GONE);
        } else {
            binding.buttonStartTime.setText(DateFormats.time(requireContext(), form.startTime));
            binding.buttonClearTime.setVisibility(View.VISIBLE);
        }
    }

    private void renderReminder(@NonNull TaskForm form) {
        boolean hasDate = form.dueDate != null;
        binding.switchReminder.setEnabled(hasDate);
        binding.switchReminder.setChecked(form.reminderEnabled);
        binding.groupReminderOffset.setVisibility(form.reminderEnabled ? View.VISIBLE : View.GONE);
        ChipUtils.check(binding.groupReminderOffset, form.reminderOffset);

        if (!hasDate) {
            showHint(getString(R.string.reminder_needs_date), null);
        } else if (form.reminderEnabled && !ReminderPermissions.canScheduleExactAlarms(requireContext())) {
            showHint(getString(R.string.reminder_inexact_hint), v -> openExactAlarmSettings());
        } else {
            binding.reminderHint.setVisibility(View.GONE);
        }
    }

    private void showHint(String text, @Nullable View.OnClickListener onClick) {
        binding.reminderHint.setText(text);
        binding.reminderHint.setVisibility(View.VISIBLE);
        binding.reminderHint.setOnClickListener(onClick);
        binding.reminderHint.setClickable(onClick != null);
    }

    private void renderErrors(@NonNull TaskValidationResult errors) {
        binding.layoutTitle.setError(errors.title == null ? null : getString(
                errors.title == TaskValidationResult.TitleError.REQUIRED
                        ? R.string.error_title_required : R.string.error_title_too_long));
        binding.layoutDescription.setError(errors.description == null ? null
                : getString(R.string.error_description_too_long));
        if (errors.reminder == null) {
            binding.reminderError.setVisibility(View.GONE);
        } else {
            binding.reminderError.setText(errors.reminder == TaskValidationResult.ReminderError.NEEDS_DATE
                    ? R.string.error_reminder_needs_date : R.string.error_reminder_in_past);
            binding.reminderError.setVisibility(View.VISIBLE);
        }
        if (errors.recurrence == null) {
            binding.repeatError.setVisibility(View.GONE);
        } else {
            binding.repeatError.setText(errors.recurrence == TaskValidationResult.RecurrenceError.NEEDS_DATE
                    ? R.string.error_repeat_needs_date : R.string.error_repeat_interval);
            binding.repeatError.setVisibility(View.VISIBLE);
        }
        if (errors.title != null) {
            binding.inputTitle.requestFocus();
        }
    }

    private void showDatePicker() {
        TaskForm form = lastForm;
        LocalDate base = form != null && form.dueDate != null
                ? LocalDate.ofEpochDay(form.dueDate) : viewModel.today();
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.field_due_date)
                .setSelection(base.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
                .build();
        picker.addOnPositiveButtonClickListener(selection -> {
            LocalDate picked = Instant.ofEpochMilli(selection).atZone(ZoneOffset.UTC).toLocalDate();
            viewModel.setDueDate((int) picked.toEpochDay());
        });
        // Whatever happens, redraw so the chips match the form again (e.g. the dialog was cancelled).
        picker.addOnDismissListener(dialog -> {
            if (binding != null && lastForm != null) render(lastForm);
        });
        picker.show(getChildFragmentManager(), "due_date");
    }

    private void showTimePicker() {
        TaskForm form = lastForm;
        int minutes = form != null && form.startTime != null ? form.startTime : 9 * 60;
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(DateFormat.is24HourFormat(requireContext()) ? TimeFormat.CLOCK_24H : TimeFormat.CLOCK_12H)
                .setHour(minutes / 60)
                .setMinute(minutes % 60)
                .setTitleText(R.string.field_start_time)
                .build();
        picker.addOnPositiveButtonClickListener(v -> viewModel.setStartTime(picker.getHour() * 60 + picker.getMinute()));
        picker.show(getChildFragmentManager(), "start_time");
    }

    private void askForNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && !ReminderPermissions.canPostNotifications(requireContext())) {
            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= 31) {
            startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:" + requireContext().getPackageName())));
        }
    }

    private void openAppSettings() {
        startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName()));
    }

    /** Permanent deletion is always confirmed first. */
    private void confirmDelete() {
        TaskForm form = lastForm;
        String title = form == null ? "" : form.title;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.task_delete_title)
                .setMessage(getString(R.string.task_delete_message, title))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> viewModel.delete())
                .show();
    }

    private void close() {
        NavHostFragment.findNavController(this).navigateUp();
    }

    private static void setTextIfChanged(com.google.android.material.textfield.TextInputEditText edit, String text) {
        Editable current = edit.getText();
        if (current == null || !current.toString().equals(text)) {
            edit.setText(text);
            edit.setSelection(text.length());
        }
    }

    @Override
    public void onDestroyView() {
        binding = null;
        categoriesBuilt = false;
        super.onDestroyView();
    }

    /** Text watcher that reports only the new text. */
    private static final class SimpleWatcher implements TextWatcher {
        private final java.util.function.Consumer<String> onChanged;

        SimpleWatcher(java.util.function.Consumer<String> onChanged) {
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
