package com.nexora.app.feature.habits.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.time.Clock;
import com.nexora.app.feature.habits.domain.HabitRules;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;

public final class DefaultHabitRepository implements HabitRepository {

    private final HabitDao dao;
    private final AppExecutors executors;
    private final Clock clock;

    public DefaultHabitRepository(@NonNull HabitDao dao, @NonNull AppExecutors executors, @NonNull Clock clock) {
        this.dao = dao;
        this.executors = executors;
        this.clock = clock;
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
            return null;
        }, callback);
    }

    @Override
    public void delete(long id, @NonNull ResultCallback<Void> callback) {
        run(() -> {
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
            dao.upsertCompletion(record);
            return null;
        }, callback);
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
