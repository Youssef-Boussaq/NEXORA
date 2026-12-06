package com.nexora.app.feature.tasks.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.core.time.Clock;
import com.nexora.app.feature.tasks.data.TaskCategoryEntity;
import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.data.TaskRepository;
import com.nexora.app.feature.tasks.domain.ReminderOffset;
import com.nexora.app.feature.tasks.domain.ReminderPlanner;
import com.nexora.app.feature.tasks.domain.TaskPriority;
import com.nexora.app.feature.tasks.domain.TaskRules;
import com.nexora.app.feature.tasks.domain.TaskStatus;
import com.nexora.app.feature.tasks.domain.TaskValidationResult;
import com.nexora.app.feature.tasks.domain.TaskValidator;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** Logic of the create/edit task screen. Survives rotation; the form lives here, not in the views. */
public class TaskEditorViewModel extends ViewModel {

    private final TaskRepository repository;
    private final Clock clock;
    private final LiveData<List<TaskCategoryEntity>> categories;
    private final MutableLiveData<TaskForm> form = new MutableLiveData<>();
    private final MutableLiveData<TaskValidationResult> errors = new MutableLiveData<>(TaskValidationResult.valid());
    private final MutableLiveData<Boolean> editing = new MutableLiveData<>(false);
    private final MutableLiveData<Event<Boolean>> closeEvents = new MutableLiveData<>();
    private final MutableLiveData<Event<Integer>> messages = new MutableLiveData<>();

    private boolean started;
    private boolean saving;
    @Nullable private TaskEntity original;

    public TaskEditorViewModel(@NonNull TaskRepository repository, @NonNull Clock clock) {
        this.repository = repository;
        this.clock = clock;
        this.categories = repository.observeCategories();
        TaskForm initial = new TaskForm();
        initial.dueDate = (int) clock.today().toEpochDay(); // new tasks default to today
        form.setValue(initial);
    }

    /** Loads the task to edit, or keeps the blank form when {@code taskId} is 0. Runs only once. */
    public void start(long taskId) {
        if (started) {
            return;
        }
        started = true;
        if (taskId == 0L) {
            return;
        }
        repository.loadTask(taskId, result -> {
            if (result.isSuccess() && result.getValue() != null) {
                original = result.getValue();
                editing.setValue(true);
                form.setValue(fromEntity(original));
            } else {
                messages.setValue(new Event<>(R.string.error_task_not_found));
                closeEvents.setValue(new Event<>(true));
            }
        });
    }

    @NonNull public LiveData<TaskForm> getForm() { return form; }
    @NonNull public LiveData<TaskValidationResult> getErrors() { return errors; }
    @NonNull public LiveData<Boolean> isEditing() { return editing; }
    @NonNull public LiveData<List<TaskCategoryEntity>> getCategories() { return categories; }
    @NonNull public LiveData<Event<Boolean>> getCloseEvents() { return closeEvents; }
    @NonNull public LiveData<Event<Integer>> getMessages() { return messages; }

    /** Chooses the first category once the list has loaded, if the user has not picked one. */
    public void onCategoriesLoaded(@NonNull List<TaskCategoryEntity> loaded) {
        TaskForm f = copyForm();
        if (f.categoryId == 0 && !loaded.isEmpty()) {
            f.categoryId = loaded.get(0).id;
            publish(f);
        }
    }

    public void setTitle(@NonNull String title) {
        TaskForm f = copyForm();
        if (!f.title.equals(title)) {
            f.title = title;
            clearError();
            publish(f);
        }
    }

    public void setDescription(@NonNull String description) {
        TaskForm f = copyForm();
        if (!f.description.equals(description)) {
            f.description = description;
            clearError();
            publish(f);
        }
    }

    public void setPriority(@NonNull TaskPriority priority) {
        TaskForm f = copyForm();
        if (f.priority != priority) {
            f.priority = priority;
            publish(f);
        }
    }

    public void setCategory(long categoryId) {
        TaskForm f = copyForm();
        if (f.categoryId != categoryId) {
            f.categoryId = categoryId;
            publish(f);
        }
    }

    public void setStatus(@NonNull TaskStatus status) {
        TaskForm f = copyForm();
        if (f.status != status) {
            f.status = status;
            publish(f);
        }
    }

    /** Clearing the date also clears the reminder, which cannot exist without a date. */
    public void setDueDate(@Nullable Integer epochDay) {
        TaskForm f = copyForm();
        if (!Objects.equals(f.dueDate, epochDay)) {
            f.dueDate = epochDay;
            if (epochDay == null) {
                f.reminderEnabled = false;
            }
            clearError();
            publish(f);
        }
    }

    public void setStartTime(@Nullable Integer minutes) {
        TaskForm f = copyForm();
        if (!Objects.equals(f.startTime, minutes)) {
            f.startTime = minutes;
            clearError();
            publish(f);
        }
    }

    public void setReminderEnabled(boolean enabled) {
        TaskForm f = copyForm();
        if (f.reminderEnabled != enabled && (!enabled || f.dueDate != null)) {
            f.reminderEnabled = enabled;
            clearError();
            publish(f);
        }
    }

    public void setReminderOffset(@NonNull ReminderOffset offset) {
        TaskForm f = copyForm();
        if (f.reminderOffset != offset) {
            f.reminderOffset = offset;
            clearError();
            publish(f);
        }
    }

    public void save() {
        if (saving) {
            return;
        }
        TaskForm f = copyForm();
        long now = clock.nowMillis();
        Long reminderAt = null;
        if (f.reminderEnabled && f.dueDate != null) {
            reminderAt = ReminderPlanner.computeReminderAt(f.dueDate, f.startTime, f.reminderOffset, clock.zone());
        }
        // A reminder needs checking only when it is new or changed, and only for tasks that are still open.
        boolean checkReminder = f.reminderEnabled && f.status.isOpen()
                && (original == null || !Objects.equals(original.reminderAt, reminderAt));
        TaskValidationResult validation = TaskValidator.validate(
                f.title, f.description, f.dueDate, checkReminder, reminderAt, now);
        errors.setValue(validation);
        if (!validation.isValid()) {
            return;
        }
        if (f.categoryId == 0) {
            messages.setValue(new Event<>(R.string.error_generic));
            return;
        }

        TaskEntity entity = original != null ? original.copy() : new TaskEntity();
        entity.title = f.title.trim();
        entity.description = f.description.trim();
        entity.priority = f.priority;
        entity.categoryId = f.categoryId;
        entity.dueDate = f.dueDate;
        entity.startTime = f.startTime;
        entity.reminderAt = f.reminderEnabled ? reminderAt : null;
        if (original != null && f.status != entity.status) {
            entity = TaskRules.withStatus(entity, f.status, now);
        }

        saving = true;
        repository.save(entity, result -> {
            saving = false;
            if (result.isSuccess()) {
                closeEvents.setValue(new Event<>(true));
            } else {
                messages.setValue(new Event<>(R.string.error_generic));
            }
        });
    }

    public void delete() {
        if (original == null || saving) {
            return;
        }
        saving = true;
        repository.delete(original.id, result -> {
            saving = false;
            if (result.isSuccess()) {
                closeEvents.setValue(new Event<>(true));
            } else {
                messages.setValue(new Event<>(R.string.error_generic));
            }
        });
    }

    @NonNull
    private TaskForm fromEntity(@NonNull TaskEntity task) {
        TaskForm f = new TaskForm();
        f.title = task.title;
        f.description = task.description;
        f.priority = task.priority;
        f.status = task.status;
        f.categoryId = task.categoryId;
        f.dueDate = task.dueDate;
        f.startTime = task.startTime;
        f.reminderEnabled = task.reminderAt != null && task.dueDate != null;
        if (f.reminderEnabled) {
            f.reminderOffset = ReminderPlanner.inferOffset(task.dueDate, task.startTime, task.reminderAt, clock.zone());
        }
        return f;
    }

    @NonNull
    private TaskForm copyForm() {
        TaskForm f = form.getValue();
        return f == null ? new TaskForm() : f.copy();
    }

    private void publish(@NonNull TaskForm f) {
        form.setValue(f);
    }

    private void clearError() {
        TaskValidationResult current = errors.getValue();
        if (current != null && !current.isValid()) {
            errors.setValue(TaskValidationResult.valid());
        }
    }

    /** Today's date, for the editor's quick date chips. */
    @NonNull
    public LocalDate today() {
        return clock.today();
    }
}
