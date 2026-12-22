package com.nexora.app.feature.habits.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.core.time.Clock;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.habits.data.HabitRepository;
import com.nexora.app.feature.habits.domain.HabitCategory;
import com.nexora.app.feature.habits.domain.HabitFrequency;
import com.nexora.app.feature.habits.domain.HabitValidationResult;
import com.nexora.app.feature.habits.domain.HabitValidator;

import java.time.LocalDate;
import java.util.Objects;

/** Logic of the create/edit habit screen. Survives rotation; the form lives here, not in the views. */
public class HabitEditorViewModel extends ViewModel {

    private final HabitRepository repository;
    private final Clock clock;
    private final MutableLiveData<HabitForm> form = new MutableLiveData<>();
    private final MutableLiveData<HabitValidationResult> errors = new MutableLiveData<>(HabitValidationResult.valid());
    private final MutableLiveData<Boolean> editing = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> archived = new MutableLiveData<>(false);
    private final MutableLiveData<Event<Boolean>> closeEvents = new MutableLiveData<>();
    private final MutableLiveData<Event<Integer>> messages = new MutableLiveData<>();

    private boolean started;
    private boolean busy;
    @Nullable private HabitEntity original;

    public HabitEditorViewModel(@NonNull HabitRepository repository, @NonNull Clock clock) {
        this.repository = repository;
        this.clock = clock;
        HabitForm initial = new HabitForm();
        initial.startDate = (int) clock.today().toEpochDay(); // new habits start today
        form.setValue(initial);
    }

    /** Loads the habit to edit, or keeps the blank form when {@code habitId} is 0. Runs only once. */
    public void start(long habitId) {
        if (started) {
            return;
        }
        started = true;
        if (habitId == 0L) {
            return;
        }
        repository.loadHabit(habitId, result -> {
            if (result.isSuccess() && result.getValue() != null) {
                original = result.getValue();
                editing.setValue(true);
                archived.setValue(original.isArchived);
                form.setValue(fromEntity(original));
            } else {
                messages.setValue(new Event<>(R.string.error_habit_not_found));
                closeEvents.setValue(new Event<>(true));
            }
        });
    }

    @NonNull public LiveData<HabitForm> getForm() { return form; }
    @NonNull public LiveData<HabitValidationResult> getErrors() { return errors; }
    @NonNull public LiveData<Boolean> isEditing() { return editing; }
    @NonNull public LiveData<Boolean> isArchived() { return archived; }
    @NonNull public LiveData<Event<Boolean>> getCloseEvents() { return closeEvents; }
    @NonNull public LiveData<Event<Integer>> getMessages() { return messages; }

    public void setName(@NonNull String name) {
        HabitForm f = copyForm();
        if (!f.name.equals(name)) {
            f.name = name;
            clearErrors();
            publish(f);
        }
    }

    public void setDescription(@NonNull String description) {
        HabitForm f = copyForm();
        if (!f.description.equals(description)) {
            f.description = description;
            clearErrors();
            publish(f);
        }
    }

    public void setCategory(@NonNull HabitCategory category) {
        HabitForm f = copyForm();
        if (f.category != category) {
            f.category = category;
            publish(f);
        }
    }

    public void setFrequency(@NonNull HabitFrequency frequency) {
        HabitForm f = copyForm();
        if (f.frequency != frequency) {
            f.frequency = frequency;
            clearErrors();
            publish(f);
        }
    }

    public void setDaysMask(int mask) {
        HabitForm f = copyForm();
        if (f.daysMask != mask) {
            f.daysMask = mask;
            clearErrors();
            publish(f);
        }
    }

    public void setIntervalDays(@Nullable Integer days) {
        HabitForm f = copyForm();
        if (!Objects.equals(f.intervalDays, days)) {
            f.intervalDays = days;
            clearErrors();
            publish(f);
        }
    }

    public void setTargetEnabled(boolean enabled) {
        HabitForm f = copyForm();
        if (f.targetEnabled != enabled) {
            f.targetEnabled = enabled;
            if (enabled && (f.targetCount == null || f.targetCount < 2)) {
                f.targetCount = 2; // a target of 1 is the same as having none
            }
            clearErrors();
            publish(f);
        }
    }

    public void setTargetCount(@Nullable Integer count) {
        HabitForm f = copyForm();
        if (!Objects.equals(f.targetCount, count)) {
            f.targetCount = count;
            clearErrors();
            publish(f);
        }
    }

    public void setTargetUnit(@NonNull String unit) {
        HabitForm f = copyForm();
        if (!f.targetUnit.equals(unit)) {
            f.targetUnit = unit;
            clearErrors();
            publish(f);
        }
    }

    public void setReminderEnabled(boolean enabled) {
        HabitForm f = copyForm();
        if (f.reminderEnabled != enabled) {
            f.reminderEnabled = enabled;
            publish(f);
        }
    }

    public void setReminderTime(int minutes) {
        HabitForm f = copyForm();
        if (f.reminderTime != minutes) {
            f.reminderTime = minutes;
            publish(f);
        }
    }

    public void setStartDate(int epochDay) {
        HabitForm f = copyForm();
        if (f.startDate != epochDay) {
            f.startDate = epochDay;
            publish(f);
        }
    }

    public void save() {
        if (busy) {
            return;
        }
        HabitForm f = copyForm();
        HabitValidationResult validation = HabitValidator.validate(f.name, f.description, f.frequency, f.daysMask,
                f.intervalDays, f.targetEnabled, f.targetCount, f.targetUnit);
        errors.setValue(validation);
        if (!validation.isValid()) {
            return;
        }

        HabitEntity entity = original != null ? original.copy() : new HabitEntity();
        entity.name = f.name.trim();
        entity.description = f.description.trim();
        entity.category = f.category;
        entity.frequencyType = f.frequency;
        entity.daysOfWeekMask = f.daysMask;
        entity.intervalDays = f.frequency == HabitFrequency.INTERVAL && f.intervalDays != null ? f.intervalDays : 1;
        entity.targetCount = f.targetEnabled && f.targetCount != null ? f.targetCount : 1;
        entity.targetUnit = f.targetEnabled ? f.targetUnit.trim() : "";
        entity.startDate = f.startDate;
        entity.reminderTime = f.reminderEnabled ? f.reminderTime : null;

        busy = true;
        repository.save(entity, result -> {
            busy = false;
            if (result.isSuccess()) {
                closeEvents.setValue(new Event<>(true));
            } else {
                messages.setValue(new Event<>(R.string.error_generic));
            }
        });
    }

    /** Archives an active habit or restores an archived one. Only for existing habits. */
    public void toggleArchived() {
        if (original == null || busy) {
            return;
        }
        busy = true;
        boolean target = !original.isArchived;
        repository.setArchived(original.id, target, result -> {
            busy = false;
            if (result.isSuccess()) {
                closeEvents.setValue(new Event<>(true));
            } else {
                messages.setValue(new Event<>(R.string.error_generic));
            }
        });
    }

    public void delete() {
        if (original == null || busy) {
            return;
        }
        busy = true;
        repository.delete(original.id, result -> {
            busy = false;
            if (result.isSuccess()) {
                closeEvents.setValue(new Event<>(true));
            } else {
                messages.setValue(new Event<>(R.string.error_generic));
            }
        });
    }

    /** Today's date, for the editor's date chips. */
    @NonNull
    public LocalDate today() {
        return clock.today();
    }

    @NonNull
    private HabitForm fromEntity(@NonNull HabitEntity habit) {
        HabitForm f = new HabitForm();
        f.name = habit.name;
        f.description = habit.description;
        f.category = habit.category;
        f.frequency = habit.frequencyType;
        f.daysMask = habit.daysOfWeekMask == 0 ? HabitForm.DEFAULT_WEEKDAYS_MASK : habit.daysOfWeekMask;
        f.intervalDays = habit.intervalDays;
        f.targetEnabled = habit.targetCount > 1 || !habit.targetUnit.isEmpty();
        f.targetCount = habit.targetCount;
        f.targetUnit = habit.targetUnit;
        f.startDate = habit.startDate;
        f.reminderEnabled = habit.reminderTime != null;
        if (habit.reminderTime != null) {
            f.reminderTime = habit.reminderTime;
        }
        return f;
    }

    @NonNull
    private HabitForm copyForm() {
        HabitForm f = form.getValue();
        return f == null ? new HabitForm() : f.copy();
    }

    private void publish(@NonNull HabitForm f) {
        form.setValue(f);
    }

    private void clearErrors() {
        HabitValidationResult current = errors.getValue();
        if (current != null && !current.isValid()) {
            errors.setValue(HabitValidationResult.valid());
        }
    }
}
