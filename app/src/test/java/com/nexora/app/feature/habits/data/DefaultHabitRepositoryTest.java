package com.nexora.app.feature.habits.data;

import static com.nexora.app.feature.habits.TestHabits.TODAY_EPOCH;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.time.FakeClock;
import com.nexora.app.feature.habits.domain.HabitFrequency;
import com.nexora.app.feature.habits.domain.HabitSchedule;

import org.junit.Before;
import org.junit.Test;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;

/** Repository rules with an in-memory DAO and direct executors: ids, timestamps, archiving, and recording progress. */
public class DefaultHabitRepositoryTest {

    private static final class DirectExecutorService extends AbstractExecutorService {
        @Override public void shutdown() { }
        @Override public List<Runnable> shutdownNow() { return new ArrayList<>(); }
        @Override public boolean isShutdown() { return false; }
        @Override public boolean isTerminated() { return false; }
        @Override public boolean awaitTermination(long timeout, TimeUnit unit) { return true; }
        @Override public void execute(Runnable command) { command.run(); }
    }

    /** Mimics Room, including the unique (habitId, date) replace behaviour and cascade delete. */
    private static final class InMemoryHabitDao implements HabitDao {
        final Map<Long, HabitEntity> habits = new HashMap<>();
        final Map<String, HabitCompletionEntity> completions = new HashMap<>();
        long nextId = 1;

        private static String key(long habitId, int date) { return habitId + ":" + date; }

        @Override public LiveData<List<HabitEntity>> observeAll() { return new MutableLiveData<>(new ArrayList<>(habits.values())); }
        @Override public LiveData<List<HabitCompletionEntity>> observeAllCompletions() { return new MutableLiveData<>(new ArrayList<>(completions.values())); }
        @Override public HabitEntity getById(long id) { HabitEntity h = habits.get(id); return h == null ? null : h.copy(); }
        @Override public long insert(HabitEntity habit) { long id = nextId++; HabitEntity c = habit.copy(); c.id = id; habits.put(id, c); return id; }
        @Override public int update(HabitEntity habit) { habits.put(habit.id, habit.copy()); return 1; }
        @Override public int deleteById(long id) {
            completions.keySet().removeIf(k -> k.startsWith(id + ":"));
            return habits.remove(id) == null ? 0 : 1;
        }
        @Override public long upsertCompletion(HabitCompletionEntity c) { completions.put(key(c.habitId, c.date), c); return 1; }
        @Override public int deleteCompletion(long habitId, int date) { return completions.remove(key(habitId, date)) == null ? 0 : 1; }
        @Override public HabitCompletionEntity getCompletion(long habitId, int date) { return completions.get(key(habitId, date)); }
        @Override public int countCompletions(long habitId) {
            int n = 0;
            for (HabitCompletionEntity c : completions.values()) if (c.habitId == habitId) n++;
            return n;
        }
    }

    private InMemoryHabitDao dao;
    private FakeClock clock;
    private DefaultHabitRepository repository;

    @Before
    public void setUp() {
        dao = new InMemoryHabitDao();
        clock = FakeClock.mondayMorning(); // 2026-03-16
        repository = new DefaultHabitRepository(dao, new AppExecutors(new DirectExecutorService(), Runnable::run), clock);
    }

    private HabitEntity newHabit(String name) {
        HabitEntity h = new HabitEntity();
        h.name = name;
        h.startDate = (int) TODAY_EPOCH - 30;
        return h;
    }

    private long save(HabitEntity habit) {
        long[] id = {0};
        repository.save(habit, result -> {
            assertTrue(result.isSuccess());
            id[0] = result.getValue();
        });
        return id[0];
    }

    private Result<?> record(long habitId, int day, int count) {
        Result<?>[] out = new Result<?>[1];
        repository.setCompletionCount(habitId, day, count, r -> out[0] = r);
        return out[0];
    }

    @Test
    public void save_newHabit_assignsIdUuidAndTimestamps() {
        long id = save(newHabit("Read"));
        HabitEntity stored = dao.habits.get(id);
        assertNotEquals(0, id);
        assertFalse(stored.uuid.isEmpty());
        assertEquals(clock.nowMillis(), stored.createdAt);
        assertEquals(clock.nowMillis(), stored.updatedAt);
    }

    @Test
    public void save_doesNotKeepAReferenceToTheCallersInstance() {
        HabitEntity input = newHabit("Read");
        long id = save(input);
        assertEquals(0, input.id);
        assertTrue(dao.habits.containsKey(id));
    }

    @Test
    public void save_existingHabit_keepsCreatedAtAndBumpsUpdatedAt() {
        long id = save(newHabit("Read"));
        clock.advanceMillis(60_000);
        HabitEntity edit = dao.getById(id);
        edit.name = "Read more";
        save(edit);
        HabitEntity stored = dao.habits.get(id);
        assertEquals("Read more", stored.name);
        assertEquals(clock.nowMillis() - 60_000, stored.createdAt);
        assertEquals(clock.nowMillis(), stored.updatedAt);
    }

    @Test
    public void archiving_setsTheFlagAndTimestamp_andRestoringClearsThem() {
        long id = save(newHabit("Read"));
        repository.setArchived(id, true, r -> assertTrue(r.isSuccess()));
        assertTrue(dao.habits.get(id).isArchived);
        assertEquals(Long.valueOf(clock.nowMillis()), dao.habits.get(id).archivedAt);

        repository.setArchived(id, false, r -> assertTrue(r.isSuccess()));
        assertFalse(dao.habits.get(id).isArchived);
        assertNull(dao.habits.get(id).archivedAt);
    }

    @Test
    public void archiving_keepsTheHistory() {
        long id = save(newHabit("Read"));
        record(id, (int) TODAY_EPOCH - 1, 1);
        repository.setArchived(id, true, r -> { });
        assertEquals(1, dao.countCompletions(id));
    }

    @Test
    public void deleting_removesTheHabitAndItsHistory() {
        long id = save(newHabit("Read"));
        record(id, (int) TODAY_EPOCH, 1);
        record(id, (int) TODAY_EPOCH - 1, 1);
        repository.delete(id, r -> assertTrue(r.isSuccess()));
        assertNull(dao.habits.get(id));
        assertEquals(0, dao.countCompletions(id));
    }

    @Test
    public void recording_twiceOnTheSameDay_keepsASingleRecord() {
        long id = save(newHabit("Read"));
        assertTrue(record(id, (int) TODAY_EPOCH, 1).isSuccess());
        assertTrue(record(id, (int) TODAY_EPOCH, 1).isSuccess());
        assertEquals(1, dao.countCompletions(id));
    }

    @Test
    public void recordingZero_clearsTheRecord() {
        long id = save(newHabit("Read"));
        record(id, (int) TODAY_EPOCH, 1);
        assertTrue(record(id, (int) TODAY_EPOCH, 0).isSuccess());
        assertEquals(0, dao.countCompletions(id));
    }

    @Test
    public void recording_isCappedAtTheTarget() {
        HabitEntity h = newHabit("Water");
        h.targetCount = 3;
        long id = save(h);
        record(id, (int) TODAY_EPOCH, 10);
        assertEquals(3, dao.getCompletion(id, (int) TODAY_EPOCH).count);
    }

    @Test
    public void recording_inTheFuture_isRefused() {
        long id = save(newHabit("Read"));
        assertFalse(record(id, (int) TODAY_EPOCH + 1, 1).isSuccess());
        assertEquals(0, dao.countCompletions(id));
    }

    @Test
    public void recording_onADayTheHabitIsNotDue_isRefused() {
        HabitEntity h = newHabit("Gym");
        h.frequencyType = HabitFrequency.WEEKLY_DAYS;
        h.daysOfWeekMask = HabitSchedule.dayBit(DayOfWeek.TUESDAY);
        long id = save(h);
        assertFalse(record(id, (int) TODAY_EPOCH, 1).isSuccess()); // today is Monday
        assertTrue(record(id, (int) TODAY_EPOCH - 6, 1).isSuccess()); // last Tuesday
    }

    @Test
    public void recording_forAnArchivedHabit_isRefused_butClearingIsAllowed() {
        long id = save(newHabit("Read"));
        record(id, (int) TODAY_EPOCH - 1, 1);
        repository.setArchived(id, true, r -> { });
        assertFalse(record(id, (int) TODAY_EPOCH, 1).isSuccess());
        assertTrue(record(id, (int) TODAY_EPOCH - 1, 0).isSuccess());
        assertEquals(0, dao.countCompletions(id));
    }

    @Test
    public void recording_forAMissingHabit_fails() {
        assertFalse(record(999, (int) TODAY_EPOCH, 1).isSuccess());
    }

    @Test
    public void loadHabit_unknownId_fails() {
        Result<?>[] outcome = new Result<?>[1];
        repository.loadHabit(5, r -> outcome[0] = r);
        assertFalse(outcome[0].isSuccess());
    }
}
