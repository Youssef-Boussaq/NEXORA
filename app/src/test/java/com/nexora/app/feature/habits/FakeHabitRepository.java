package com.nexora.app.feature.habits;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.habits.data.HabitRepository;
import com.nexora.app.feature.habits.domain.HabitRules;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** In-memory {@link HabitRepository} that answers synchronously and mimics the real write rules. */
public final class FakeHabitRepository implements HabitRepository {

    public final MutableLiveData<List<HabitEntity>> habits = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<List<HabitCompletionEntity>> completions = new MutableLiveData<>(new ArrayList<>());

    public final List<HabitEntity> saved = new ArrayList<>();
    public final List<Long> deleted = new ArrayList<>();
    public final List<String> archiveCalls = new ArrayList<>();
    public LocalDate today = TestHabits.TODAY;
    public boolean failNextWrite;
    private long nextId = 100;

    public void setHabits(HabitEntity... items) {
        List<HabitEntity> list = new ArrayList<>();
        for (HabitEntity h : items) list.add(h);
        habits.setValue(list);
    }

    public void setCompletions(HabitCompletionEntity... items) {
        List<HabitCompletionEntity> list = new ArrayList<>();
        for (HabitCompletionEntity c : items) list.add(c);
        completions.setValue(list);
    }

    public final List<String> notes = new ArrayList<>();

    @Override
    public void setNote(long habitId, int epochDay, @NonNull String note, @NonNull ResultCallback<Void> callback) {
        if (failNextWrite) {
            failNextWrite = false;
            callback.onResult(Result.failure(new RuntimeException("boom")));
            return;
        }
        notes.add(habitId + ":" + epochDay + ":" + note);
        callback.onResult(Result.success(null));
    }

    @androidx.annotation.Nullable @Override public HabitEntity getHabitBlocking(long id) { return null; }
    @Override public int getCompletionCountBlocking(long habitId, int epochDay) { return 0; }
    @NonNull @Override public List<HabitEntity> getActiveWithReminderBlocking() { return new ArrayList<>(); }
    @NonNull @Override public List<HabitEntity> getAllHabitsBlocking() { return new ArrayList<>(); }
    @NonNull @Override public List<HabitCompletionEntity> getAllCompletionsBlocking() { return new ArrayList<>(); }

    @NonNull @Override public LiveData<List<HabitEntity>> observeHabits() { return habits; }

    @NonNull @Override public LiveData<List<HabitCompletionEntity>> observeCompletions() { return completions; }

    @Override
    public void loadHabit(long id, @NonNull ResultCallback<HabitEntity> callback) {
        for (HabitEntity h : habits.getValue()) {
            if (h.id == id) {
                callback.onResult(Result.success(h.copy()));
                return;
            }
        }
        callback.onResult(Result.failure(new IllegalStateException("missing")));
    }

    @Override
    public void save(@NonNull HabitEntity habit, @NonNull ResultCallback<Long> callback) {
        if (consumeFailure(callback)) return;
        HabitEntity copy = habit.copy();
        if (copy.id == 0) copy.id = nextId++;
        saved.add(copy);
        callback.onResult(Result.success(copy.id));
    }

    @Override
    public void setArchived(long id, boolean archived, @NonNull ResultCallback<Void> callback) {
        if (consumeFailure(callback)) return;
        archiveCalls.add(id + ":" + archived);
        List<HabitEntity> updated = new ArrayList<>();
        for (HabitEntity h : habits.getValue()) {
            HabitEntity c = h.copy();
            if (c.id == id) c.isArchived = archived;
            updated.add(c);
        }
        habits.setValue(updated);
        callback.onResult(Result.success(null));
    }

    @Override
    public void delete(long id, @NonNull ResultCallback<Void> callback) {
        if (consumeFailure(callback)) return;
        deleted.add(id);
        callback.onResult(Result.success(null));
    }

    @Override
    public void setCompletionCount(long habitId, int epochDay, int count, @NonNull ResultCallback<Void> callback) {
        if (consumeFailure(callback)) return;
        HabitEntity habit = null;
        for (HabitEntity h : habits.getValue()) {
            if (h.id == habitId) habit = h;
        }
        int capped = habit == null ? count : Math.min(count, habit.targetCount);
        if (capped > 0 && (habit == null || !HabitRules.canRecord(habit, epochDay, today))) {
            callback.onResult(Result.failure(new IllegalArgumentException("cannot record")));
            return;
        }
        List<HabitCompletionEntity> updated = new ArrayList<>();
        for (HabitCompletionEntity c : completions.getValue()) {
            if (!(c.habitId == habitId && c.date == epochDay)) updated.add(c);
        }
        if (capped > 0) {
            HabitCompletionEntity c = new HabitCompletionEntity();
            c.habitId = habitId;
            c.date = epochDay;
            c.count = capped;
            updated.add(c);
        }
        completions.setValue(updated);
        callback.onResult(Result.success(null));
    }

    private <T> boolean consumeFailure(ResultCallback<T> callback) {
        if (failNextWrite) {
            failNextWrite = false;
            callback.onResult(Result.failure(new RuntimeException("boom")));
            return true;
        }
        return false;
    }
}
