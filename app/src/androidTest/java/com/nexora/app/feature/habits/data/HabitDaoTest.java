package com.nexora.app.feature.habits.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.nexora.app.core.database.NexoraDatabase;
import com.nexora.app.feature.habits.domain.HabitCategory;
import com.nexora.app.feature.habits.domain.HabitFrequency;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Room behaviour that the Habits rules rely on: one record per habit and day, cascade delete, ordering. */
@RunWith(AndroidJUnit4.class)
public class HabitDaoTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutor = new InstantTaskExecutorRule();

    private NexoraDatabase db;
    private HabitDao dao;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, NexoraDatabase.class).build();
        dao = db.habitDao();
    }

    @After
    public void tearDown() {
        db.close();
    }

    private static HabitEntity habit(String name) {
        HabitEntity h = new HabitEntity();
        h.uuid = UUID.randomUUID().toString();
        h.name = name;
        h.startDate = 20_000;
        h.createdAt = 1L;
        h.updatedAt = 1L;
        return h;
    }

    private static HabitCompletionEntity completion(long habitId, int date, int count) {
        HabitCompletionEntity c = new HabitCompletionEntity();
        c.habitId = habitId;
        c.date = date;
        c.count = count;
        c.completedAt = 5L;
        return c;
    }

    @Test
    public void insertAndGet_roundTripsEveryField() {
        HabitEntity h = habit("Drink water");
        h.description = "Stay hydrated";
        h.category = HabitCategory.HEALTH;
        h.frequencyType = HabitFrequency.WEEKLY_DAYS;
        h.daysOfWeekMask = 21;
        h.intervalDays = 3;
        h.targetCount = 8;
        h.targetUnit = "glasses";
        h.isArchived = true;
        h.archivedAt = 99L;
        long id = dao.insert(h);

        HabitEntity loaded = dao.getById(id);
        assertNotNull(loaded);
        assertTrue(loaded.sameContent(withId(h, id)));
        assertEquals(HabitCategory.HEALTH, loaded.category);
        assertEquals(HabitFrequency.WEEKLY_DAYS, loaded.frequencyType);
        assertEquals(Long.valueOf(99L), loaded.archivedAt);
    }

    private static HabitEntity withId(HabitEntity h, long id) {
        HabitEntity c = h.copy();
        c.id = id;
        return c;
    }

    @Test
    public void update_changesStoredValues() {
        long id = dao.insert(habit("Old"));
        HabitEntity loaded = dao.getById(id);
        loaded.name = "New";
        loaded.targetCount = 5;
        dao.update(loaded);
        assertEquals("New", dao.getById(id).name);
        assertEquals(5, dao.getById(id).targetCount);
    }

    @Test
    public void upsert_twiceForTheSameDay_leavesOneRecordWithTheLatestCount() {
        long id = dao.insert(habit("Read"));
        dao.upsertCompletion(completion(id, 20_010, 1));
        dao.upsertCompletion(completion(id, 20_010, 3));
        assertEquals(1, dao.countCompletions(id));
        assertEquals(3, dao.getCompletion(id, 20_010).count);
    }

    @Test
    public void differentDays_areSeparateRecords() {
        long id = dao.insert(habit("Read"));
        dao.upsertCompletion(completion(id, 20_010, 1));
        dao.upsertCompletion(completion(id, 20_011, 1));
        assertEquals(2, dao.countCompletions(id));
    }

    @Test
    public void sameDayForDifferentHabits_areSeparateRecords() {
        long a = dao.insert(habit("A"));
        long b = dao.insert(habit("B"));
        dao.upsertCompletion(completion(a, 20_010, 1));
        dao.upsertCompletion(completion(b, 20_010, 1));
        assertEquals(1, dao.countCompletions(a));
        assertEquals(1, dao.countCompletions(b));
    }

    @Test
    public void deleteCompletion_removesOnlyThatDay() {
        long id = dao.insert(habit("Read"));
        dao.upsertCompletion(completion(id, 20_010, 1));
        dao.upsertCompletion(completion(id, 20_011, 1));
        assertEquals(1, dao.deleteCompletion(id, 20_010));
        assertNull(dao.getCompletion(id, 20_010));
        assertNotNull(dao.getCompletion(id, 20_011));
        assertEquals(0, dao.deleteCompletion(id, 20_010)); // already gone
    }

    @Test
    public void deletingAHabit_cascadesToItsHistory_andLeavesOthersAlone() {
        long a = dao.insert(habit("A"));
        long b = dao.insert(habit("B"));
        dao.upsertCompletion(completion(a, 20_010, 1));
        dao.upsertCompletion(completion(a, 20_011, 1));
        dao.upsertCompletion(completion(b, 20_010, 1));

        assertEquals(1, dao.deleteById(a));
        assertEquals(0, dao.countCompletions(a));
        assertEquals(1, dao.countCompletions(b));
        assertNull(dao.getById(a));
    }

    @Test
    public void aCompletionForAMissingHabit_isRejectedByTheForeignKey() {
        try {
            dao.upsertCompletion(completion(9_999L, 20_010, 1));
            fail("expected a foreign key violation");
        } catch (SQLiteConstraintException expected) {
            // habit 9999 does not exist
        }
    }

    @Test
    public void duplicateUuid_isRejected() {
        HabitEntity a = habit("A");
        HabitEntity b = habit("B");
        b.uuid = a.uuid;
        dao.insert(a);
        try {
            dao.insert(b);
            fail("expected unique uuid violation");
        } catch (SQLiteConstraintException expected) {
            // uuid must be unique
        }
    }

    @Test
    public void observeAll_listsActiveHabitsFirst_thenArchived_eachAlphabeticallyIgnoringCase() throws Exception {
        HabitEntity archived = habit("Aaa archived");
        archived.isArchived = true;
        dao.insert(archived);
        dao.insert(habit("banana"));
        dao.insert(habit("Apple"));
        dao.insert(habit("cherry"));

        List<HabitEntity> all = await(dao.observeAll());
        assertEquals("Apple", all.get(0).name);
        assertEquals("banana", all.get(1).name);
        assertEquals("cherry", all.get(2).name);
        assertEquals("Aaa archived", all.get(3).name);
    }

    @Test
    public void observeAllCompletions_returnsEveryRecordOrderedByDate() throws Exception {
        long id = dao.insert(habit("Read"));
        dao.upsertCompletion(completion(id, 20_012, 1));
        dao.upsertCompletion(completion(id, 20_010, 1));
        dao.upsertCompletion(completion(id, 20_011, 1));
        List<HabitCompletionEntity> all = await(dao.observeAllCompletions());
        assertEquals(3, all.size());
        assertEquals(20_010, all.get(0).date);
        assertEquals(20_012, all.get(2).date);
    }

    /** Waits for the first value of a Room LiveData. */
    private static <T> T await(LiveData<T> liveData) throws InterruptedException {
        AtomicReference<T> value = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        androidx.lifecycle.Observer<T> observer = v -> {
            value.set(v);
            latch.countDown();
        };
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> liveData.observeForever(observer));
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> liveData.removeObserver(observer));
        return value.get();
    }
}
