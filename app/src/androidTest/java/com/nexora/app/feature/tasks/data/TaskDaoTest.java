package com.nexora.app.feature.tasks.data;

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

import com.nexora.app.core.database.NexoraDatabase;
import com.nexora.app.feature.tasks.domain.TaskPriority;
import com.nexora.app.feature.tasks.domain.TaskStatus;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class TaskDaoTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutor = new InstantTaskExecutorRule();

    private NexoraDatabase db;
    private TaskDao taskDao;
    private TaskCategoryDao categoryDao;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, NexoraDatabase.class)
                .allowMainThreadQueries()
                .addCallback(NexoraDatabase.seedCallback())
                .build();
        taskDao = db.taskDao();
        categoryDao = db.taskCategoryDao();
    }

    @After
    public void tearDown() {
        db.close();
    }

    private static TaskEntity task(String title, long categoryId, Integer dueDate) {
        TaskEntity t = new TaskEntity();
        t.uuid = java.util.UUID.randomUUID().toString();
        t.title = title;
        t.categoryId = categoryId;
        t.dueDate = dueDate;
        t.createdAt = 1L;
        t.updatedAt = 1L;
        return t;
    }

    @Test
    public void newDatabase_hasFiveSeededCategories() {
        List<TaskCategoryEntity> categories = categoryDao.getAll();
        assertEquals(5, categories.size());
        assertEquals("Personal", categories.get(0).name);
        assertEquals("Other", categories.get(4).name);
        assertTrue(categories.get(0).isDefault);
    }

    @Test
    public void insertAndGet_roundTripsEveryField() {
        long categoryId = categoryDao.getAll().get(1).id;
        TaskEntity t = task("Write report", categoryId, 20_000);
        t.description = "Quarterly";
        t.priority = TaskPriority.URGENT;
        t.status = TaskStatus.IN_PROGRESS;
        t.startTime = 540;
        t.reminderAt = 123_456_789L;
        long id = taskDao.insert(t);

        TaskEntity loaded = taskDao.getById(id);
        assertNotNull(loaded);
        assertEquals("Write report", loaded.title);
        assertEquals("Quarterly", loaded.description);
        assertEquals(TaskPriority.URGENT, loaded.priority);
        assertEquals(TaskStatus.IN_PROGRESS, loaded.status);
        assertEquals(Integer.valueOf(20_000), loaded.dueDate);
        assertEquals(Integer.valueOf(540), loaded.startTime);
        assertEquals(Long.valueOf(123_456_789L), loaded.reminderAt);
        assertNull(loaded.completedAt);
    }

    @Test
    public void update_changesStoredValues() {
        long id = taskDao.insert(task("Old", categoryDao.getAll().get(0).id, null));
        TaskEntity loaded = taskDao.getById(id);
        loaded.title = "New";
        loaded.status = TaskStatus.COMPLETED;
        loaded.completedAt = 99L;
        taskDao.update(loaded);

        TaskEntity again = taskDao.getById(id);
        assertEquals("New", again.title);
        assertEquals(TaskStatus.COMPLETED, again.status);
        assertEquals(Long.valueOf(99L), again.completedAt);
    }

    @Test
    public void deleteById_removesTask() {
        long id = taskDao.insert(task("Gone", categoryDao.getAll().get(0).id, null));
        assertEquals(1, taskDao.deleteById(id));
        assertNull(taskDao.getById(id));
    }

    @Test
    public void insert_withUnknownCategory_isRejectedByForeignKey() {
        try {
            taskDao.insert(task("Orphan", 9_999L, null));
            fail("expected a foreign key violation");
        } catch (SQLiteConstraintException expected) {
            // category 9999 does not exist
        }
    }

    @Test
    public void deletingCategoryInUse_isRestricted() {
        long categoryId = categoryDao.getAll().get(0).id;
        taskDao.insert(task("Uses category", categoryId, null));
        try {
            db.getOpenHelper().getWritableDatabase().execSQL("DELETE FROM task_category WHERE id = " + categoryId);
            fail("expected RESTRICT to block the delete");
        } catch (SQLiteConstraintException expected) {
            // a category that still has tasks cannot be deleted
        }
    }

    @Test
    public void duplicateUuid_isRejected() {
        long categoryId = categoryDao.getAll().get(0).id;
        TaskEntity a = task("A", categoryId, null);
        TaskEntity b = task("B", categoryId, null);
        b.uuid = a.uuid;
        taskDao.insert(a);
        try {
            taskDao.insert(b);
            fail("expected unique uuid violation");
        } catch (SQLiteConstraintException expected) {
            // uuid must be unique
        }
    }

    @Test
    public void observeAll_ordersByDateWithUndatedLast() throws Exception {
        long categoryId = categoryDao.getAll().get(0).id;
        taskDao.insert(task("undated", categoryId, null));
        taskDao.insert(task("later", categoryId, 200));
        taskDao.insert(task("sooner", categoryId, 100));

        List<TaskEntity> all = await(taskDao.observeAll());
        assertEquals("sooner", all.get(0).title);
        assertEquals("later", all.get(1).title);
        assertEquals("undated", all.get(2).title);
    }

    @Test
    public void getFutureReminders_returnsOnlyOpenTasksWithFutureReminder() {
        long categoryId = categoryDao.getAll().get(0).id;
        TaskEntity future = task("future", categoryId, 1);
        future.reminderAt = 2_000L;
        TaskEntity past = task("past", categoryId, 1);
        past.reminderAt = 500L;
        TaskEntity done = task("done", categoryId, 1);
        done.reminderAt = 3_000L;
        done.status = TaskStatus.COMPLETED;
        TaskEntity none = task("none", categoryId, 1);
        taskDao.insert(future);
        taskDao.insert(past);
        taskDao.insert(done);
        taskDao.insert(none);

        List<TaskEntity> result = taskDao.getFutureReminders(1_000L);
        assertEquals(1, result.size());
        assertEquals("future", result.get(0).title);
    }

    /** Waits for the first value of a Room LiveData (the instant executor rule makes it deliver synchronously). */
    private static <T> T await(LiveData<T> liveData) throws InterruptedException {
        AtomicReference<T> value = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        androidx.lifecycle.Observer<T> observer = v -> {
            value.set(v);
            latch.countDown();
        };
        InstrumentationHelper.runOnMain(() -> liveData.observeForever(observer));
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        InstrumentationHelper.runOnMain(() -> liveData.removeObserver(observer));
        return value.get();
    }
}
