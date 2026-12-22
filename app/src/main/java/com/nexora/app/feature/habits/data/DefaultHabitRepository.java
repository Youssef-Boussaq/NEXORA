package com.nexora.app.feature.habits.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.notification.HabitReminderScheduler;
import com.nexora.app.core.time.Clock;
import com.nexora.app.feature.habits.domain.HabitReminderPlanner;
import com.nexora.app.feature.habits.domain.HabitRules;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;

public final class DefaultHabitRepository implements HabitRepository {

    private final HabitDao dao;
    private final AppExecutors executors;
    private final Clock clock;
    private final HabitReminderScheduler reminders;

    public DefaultHabitRepository(@NonNull HabitDao dao, @NonNull AppExecutors executors, @NonNull Clock clock,
                                  @NonNull HabitReminderScheduler reminders) {
        this.dao = dao;
        this.executors = executors;
        this.clock = clock;
        this.reminders = reminders;
    }

    @NonNull
    @Override
    public LiveData<List<HabitEntity>> observeHabits() {
        return dao.observeAll();
    }

    @NonNull
    @Override
    public LiveData<List<HabitCompletionEntity>> observeCompletions() {
        return dao.observeAllCompletions();
    }

    @Override
    public void loadHabit(long id, @NonNull ResultCallback<HabitEntity> callback) {
        run(() -> requireHabit(id), callback);
    }

    @Override
    public void save(@NonNull HabitEntity habit, @NonNull ResultCallback<Long> callback) {
        HabitEntity copy = habit.copy(); // the caller may keep editing its instance
        run(() -> {
            long now = clock.nowMillis();
            copy.updatedAt = now;
            if (copy.id == 0) {
                if (copy.uuid.isEmpty()) {
                    copy.uuid = UUID.randomUUID().toString();
                }
                copy.createdAt = now;
                copy.id = dao.insert(copy);
            } else {
                dao.update(copy);
            }
            syncReminder(copy);
            return copy.id;
        }, callback);
    }

    @Override
    public void setArchived(long id, boolean archived, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            HabitEntity habit = requireHabit(id);
            long now = clock.nowMillis();
            habit.isArchived = archived;
            habit.archivedAt = archived ? now : null;
            habit.updatedAt = now;
            dao.update(habit);
            syncReminder(habit); // archiving stops the reminder, restoring brings it back
            return null;
        }, callback);
    }

    @Override
    public void delete(long id, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            reminders.cancel(id);
            dao.deleteById(id); // the completion history is removed by the foreign key cascade
            return null;
        }, callback);
    }

    @Override
    public void setCompletionCount(long habitId, int epochDay, int count, @NonNull ResultCallback<Void> callback) {
        run(() -> {
            HabitEntity habit = requireHabit(habitId);
            int capped = Math.min(count, habit.targetCount);
            if (capped <= 0) {
                dao.deleteCompletion(habitId, epochDay);
                return null;
            }
            if (!HabitRules.canRecord(habit, epochDay, clock.today())) {
                throw new IllegalArgumentException("Progress cannot be recorded for this habit on that day");
            }
            HabitCompletionEntity record = new HabitCompletionEntity();
            record.habitId = habitId;
            record.date = epochDay;
            record.count = capped;
            record.completedAt = clock.nowMillis();
            HabitCompletionEntity existing = dao.getCompletion(habitId, epochDay);
            record.note = existing == null ? "" : existing.note; // the upsert replaces the row: keep its note
            dao.upsertCompletion(record);
            return null;
        }, callback);
    }

    @Override
    public void setNote(long habitId, int epochDay, @NonNull String note, @NonNull ResultCallback<Void> callback) {
        String text = note.trim();
        run(() -> {
            if (text.length() > HabitRules.MAX_NOTE_LENGTH) {
                throw new IllegalArgumentException("The note is too long");
            }
            if (dao.updateNote(habitId, epochDay, text) == 0) {
                throw new IllegalStateException("There is no check-in on that day");
            }
            return null;
        }, callback);
    }

    @Override
    public HabitEntity getHabitBlocking(long id) {
        return dao.getById(id);
    }

    @Override
    public int getCompletionCountBlocking(long habitId, int epochDay) {
        HabitCompletionEntity record = dao.getCompletion(habitId, epochDay);
        return record == null ? 0 : record.count;
    }

    @NonNull
    @Override
    public List<HabitEntity> getActiveWithReminderBlocking() {
        return dao.getActiveWithReminder();
    }

    @NonNull
    @Override
    public List<HabitEntity> getAllHabitsBlocking() {
        return dao.getAll();
    }

    @NonNull
    @Override
    public List<HabitCompletionEntity> getAllCompletionsBlocking() {
        return dao.getAllCompletions();
    }

    /** Schedules the next reminder of an active habit that has one, and cancels it otherwise. */
    private void syncReminder(HabitEntity habit) {
        Long at = HabitReminderPlanner.nextReminderAt(habit, clock.nowMillis(), clock.zone());
        if (at == null) {
            reminders.cancel(habit.id);
        } else {
            reminders.schedule(habit.id, at);
        }
    }

    private HabitEntity requireHabit(long id) {
        HabitEntity habit = dao.getById(id);
        if (habit == null) {
            throw new IllegalStateException("Habit " + id + " not found");
        }
        return habit;
    }

    private <T> void run(Callable<T> work, ResultCallback<T> callback) {
        executors.diskIO().execute(() -> {
            Result<T> result;
            try {
                result = Result.success(work.call());
            } catch (Exception e) {
                result = Result.failure(e);
            }
            Result<T> finalResult = result;
            executors.mainThread().execute(() -> callback.onResult(finalResult));
        });
    }
}
