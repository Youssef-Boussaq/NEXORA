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
        @Override public List<HabitEntity> getAll() { return new ArrayList<>(habits.values()); }
        @Override public List<HabitCompletionEntity> getAllCompletions() { return new ArrayList<>(completions.values()); }
        @Override public List<HabitEntity> getActiveWithReminder() {
            List<HabitEntity> out = new ArrayList<>();
            for (HabitEntity h : habits.values()) if (!h.isArchived && h.reminderTime != null) out.add(h.copy());
            return out;
        }
        @Override public int updateNote(long habitId, int date, String note) {
            HabitCompletionEntity c = completions.get(key(habitId, date));
            if (c == null) return 0;
            c.note = note;
            return 1;
        }
        @Override public int countCompletions(long habitId) {
            int n = 0;
            for (HabitCompletionEntity c : completions.values()) if (c.habitId == habitId) n++;
            return n;
        }
    }

    /** Remembers which alarms were set and cancelled. */
    private static final class RecordingHabitScheduler implements com.nexora.app.core.notification.HabitReminderScheduler {
        final Map<Long, Long> scheduled = new HashMap<>();
        final List<Long> cancelled = new ArrayList<>();
        @Override public void schedule(long habitId, long triggerAtMillis) { scheduled.put(habitId, triggerAtMillis); }
        @Override public void cancel(long habitId) { scheduled.remove(habitId); cancelled.add(habitId); }
    }

    private RecordingHabitScheduler scheduler;
    private InMemoryHabitDao dao;
    private FakeClock clock;
    private DefaultHabitRepository repository;

    @Before
    public void setUp() {
        dao = new InMemoryHabitDao();
        clock = FakeClock.mondayMorning(); // 2026-03-16
        scheduler = new RecordingHabitScheduler();
        repository = new DefaultHabitRepository(dao, new AppExecutors(new DirectExecutorService(), Runnable::run), clock, scheduler);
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

    // ---- reminders and notes (Phase 13) ----

    private long reminderAt(int dayOffset, int hour, int minute) {
        return java.time.LocalDate.of(2026, 3, 16).plusDays(dayOffset).atTime(hour, minute)
                .atZone(java.time.ZoneId.of("Africa/Casablanca")).toInstant().toEpochMilli();
    }

    @Test
    public void aHabitWithAReminder_getsItsNextAlarm() {
        HabitEntity habit = newHabit("Read");
        habit.reminderTime = 20 * 60;
        long id = save(habit);
        assertEquals(Long.valueOf(reminderAt(0, 20, 0)), scheduler.scheduled.get(id)); // today 20:00, it is 09:00
    }

    @Test
    public void savingWithoutAReminder_cancelsTheAlarm() {
        HabitEntity habit = newHabit("Read");
        habit.reminderTime = 20 * 60;
        long id = save(habit);
        HabitEntity edited = dao.getById(id);
        edited.reminderTime = null;
        save(edited);
        assertTrue(scheduler.cancelled.contains(id));
        assertTrue(!scheduler.scheduled.containsKey(id));
    }

    @Test
    public void archivingStopsTheReminder_andRestoringBringsItBack() {
        HabitEntity habit = newHabit("Read");
        habit.reminderTime = 20 * 60;
        long id = save(habit);
        repository.setArchived(id, true, r -> assertTrue(r.isSuccess()));
        assertTrue(!scheduler.scheduled.containsKey(id));
        repository.setArchived(id, false, r -> assertTrue(r.isSuccess()));
        assertEquals(Long.valueOf(reminderAt(0, 20, 0)), scheduler.scheduled.get(id));
    }

    @Test
    public void deletingAHabit_cancelsItsAlarm() {
        HabitEntity habit = newHabit("Read");
        habit.reminderTime = 20 * 60;
        long id = save(habit);
        repository.delete(id, r -> assertTrue(r.isSuccess()));
        assertTrue(scheduler.cancelled.contains(id));
        assertTrue(!scheduler.scheduled.containsKey(id));
    }

    @Test
    public void aWeeklyHabit_isScheduledForItsNextDay() {
        HabitEntity habit = newHabit("Gym");
        habit.frequencyType = com.nexora.app.feature.habits.domain.HabitFrequency.WEEKLY_DAYS;
        habit.daysOfWeekMask = com.nexora.app.feature.habits.domain.HabitSchedule.dayBit(java.time.DayOfWeek.WEDNESDAY);
        habit.reminderTime = 7 * 60;
        long id = save(habit);
        assertEquals(Long.valueOf(reminderAt(2, 7, 0)), scheduler.scheduled.get(id)); // Wednesday
    }

    @Test
    public void aNote_needsACheckIn_isTrimmed_andSurvivesChangingTheCount() {
        long id = save(newHabit("Water"));
        HabitEntity water = dao.getById(id);
        water.targetCount = 3;
        save(water);
        int day = (int) TODAY_EPOCH;

        Result<?>[] out = new Result<?>[1];
        repository.setNote(id, day, "no record yet", r -> out[0] = r);
        assertTrue(!out[0].isSuccess()); // a note belongs to a check-in

        assertTrue(record(id, day, 1).isSuccess());
        repository.setNote(id, day, "  felt good  ", r -> out[0] = r);
        assertTrue(out[0].isSuccess());
        assertEquals("felt good", dao.getCompletion(id, day).note);

        assertTrue(record(id, day, 2).isSuccess()); // more progress replaces the row...
        assertEquals("felt good", dao.getCompletion(id, day).note); // ...but not the note
        assertEquals(2, dao.getCompletion(id, day).count);

        repository.setNote(id, day, "", r -> out[0] = r); // empty text clears it
        assertEquals("", dao.getCompletion(id, day).note);
    }

    @Test
    public void aNoteThatIsTooLong_isRefused() {
        long id = save(newHabit("Read"));
        record(id, (int) TODAY_EPOCH, 1);
        Result<?>[] out = new Result<?>[1];
        repository.setNote(id, (int) TODAY_EPOCH, new String(new char[201]).replace((char) 0, (char) 120), r -> out[0] = r);
        assertTrue(!out[0].isSuccess());
        assertEquals("", dao.getCompletion(id, (int) TODAY_EPOCH).note);
    }

    @Test
    public void clearingAnEntry_removesItsNoteToo() {
        long id = save(newHabit("Read"));
        record(id, (int) TODAY_EPOCH, 1);
        repository.setNote(id, (int) TODAY_EPOCH, "x", r -> { });
        record(id, (int) TODAY_EPOCH, 0);
        assertNull(dao.getCompletion(id, (int) TODAY_EPOCH));
    }

    @Test
    public void theBlockingReads_serveTheReceiverAndTheWidget() {
        HabitEntity habit = newHabit("Read");
        habit.reminderTime = 600;
        long id = save(habit);
        long plain = save(newHabit("Plain"));
        record(id, (int) TODAY_EPOCH, 1);
        assertEquals("Read", repository.getHabitBlocking(id).name);
        assertNull(repository.getHabitBlocking(999));
        assertEquals(1, repository.getCompletionCountBlocking(id, (int) TODAY_EPOCH));
        assertEquals(0, repository.getCompletionCountBlocking(plain, (int) TODAY_EPOCH));
        assertEquals(1, repository.getActiveWithReminderBlocking().size());
        assertEquals(2, repository.getAllHabitsBlocking().size());
        assertEquals(1, repository.getAllCompletionsBlocking().size());
    }
}
