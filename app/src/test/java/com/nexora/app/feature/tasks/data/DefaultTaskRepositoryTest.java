package com.nexora.app.feature.tasks.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.notification.ReminderScheduler;
import com.nexora.app.core.time.FakeClock;
import com.nexora.app.feature.tasks.domain.TaskStatus;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;

/** Repository behaviour with in-memory DAOs and direct executors: timestamps, uuid and reminder syncing. */
public class DefaultTaskRepositoryTest {

    private static final class DirectExecutorService extends AbstractExecutorService {
        @Override public void shutdown() { }
        @Override public List<Runnable> shutdownNow() { return new ArrayList<>(); }
        @Override public boolean isShutdown() { return false; }
        @Override public boolean isTerminated() { return false; }
        @Override public boolean awaitTermination(long timeout, TimeUnit unit) { return true; }
        @Override public void execute(Runnable command) { command.run(); }
    }

    private static final class InMemoryTaskDao implements TaskDao {
        final Map<Long, TaskEntity> rows = new HashMap<>();
        long nextId = 1;

        @Override public LiveData<List<TaskEntity>> observeAll() { return new MutableLiveData<>(new ArrayList<>(rows.values())); }
        @Override public TaskEntity getById(long id) { TaskEntity t = rows.get(id); return t == null ? null : t.copy(); }
        @Override public List<TaskEntity> getFutureReminders(long nowMillis) { return new ArrayList<>(); }
        @Override public long insert(TaskEntity task) { long id = nextId++; TaskEntity c = task.copy(); c.id = id; rows.put(id, c); return id; }
        @Override public int update(TaskEntity task) { rows.put(task.id, task.copy()); return 1; }
        @Override public int deleteById(long id) { return rows.remove(id) == null ? 0 : 1; }
    }

    private static final class InMemoryCategoryDao implements TaskCategoryDao {
        @Override public LiveData<List<TaskCategoryEntity>> observeAll() { return new MutableLiveData<>(new ArrayList<>()); }
        @Override public List<TaskCategoryEntity> getAll() { return new ArrayList<>(); }
        @Override public long insert(TaskCategoryEntity category) { return 1; }
    }

    private static final class RecordingScheduler implements ReminderScheduler {
        final Map<Long, Long> scheduled = new HashMap<>();
        final List<Long> cancelled = new ArrayList<>();

        @Override public void schedule(long taskId, long triggerAtMillis) { scheduled.put(taskId, triggerAtMillis); }
        @Override public void cancel(long taskId) { scheduled.remove(taskId); cancelled.add(taskId); }
    }

    private InMemoryTaskDao dao;
    private RecordingScheduler scheduler;
    private FakeClock clock;
    private DefaultTaskRepository repository;

    @Before
    public void setUp() {
        dao = new InMemoryTaskDao();
        scheduler = new RecordingScheduler();
        clock = FakeClock.mondayMorning();
        AppExecutors executors = new AppExecutors(new DirectExecutorService(), Runnable::run);
        repository = new DefaultTaskRepository(dao, new InMemoryCategoryDao(), executors, clock, scheduler);
    }

    private TaskEntity newTask(String title) {
        TaskEntity t = new TaskEntity();
        t.title = title;
        t.categoryId = 1;
        return t;
    }

    private long save(TaskEntity task) {
        long[] id = {0};
        repository.save(task, result -> {
            assertTrue(result.isSuccess());
            id[0] = result.getValue();
        });
        return id[0];
    }

    @Test
    public void save_newTask_assignsIdUuidAndTimestamps() {
        long id = save(newTask("A"));
        TaskEntity stored = dao.rows.get(id);
        assertNotEquals(0, id);
        assertFalse(stored.uuid.isEmpty());
        assertEquals(clock.nowMillis(), stored.createdAt);
        assertEquals(clock.nowMillis(), stored.updatedAt);
    }

    @Test
    public void save_doesNotKeepAReferenceToTheCallersInstance() {
        TaskEntity input = newTask("A");
        long id = save(input);
        assertEquals(0, input.id);          // the caller's object is untouched
        assertNotNull(dao.rows.get(id));
    }

    @Test
    public void save_existingTask_keepsCreatedAtAndBumpsUpdatedAt() {
        long id = save(newTask("A"));
        clock.advanceMillis(60_000);
        TaskEntity edit = dao.getById(id);
        edit.title = "B";
        save(edit);
        TaskEntity stored = dao.rows.get(id);
        assertEquals("B", stored.title);
        assertEquals(clock.nowMillis() - 60_000, stored.createdAt);
        assertEquals(clock.nowMillis(), stored.updatedAt);
    }

    @Test
    public void save_withFutureReminder_schedulesAnAlarm() {
        TaskEntity t = newTask("A");
        t.reminderAt = clock.nowMillis() + 3_600_000L;
        long id = save(t);
        assertEquals(Long.valueOf(t.reminderAt), scheduler.scheduled.get(id));
    }

    @Test
    public void save_withPastOrNoReminder_schedulesNothing() {
        TaskEntity past = newTask("past");
        past.reminderAt = clock.nowMillis() - 1;
        long pastId = save(past);
        long noneId = save(newTask("none"));
        assertTrue(scheduler.scheduled.isEmpty());
        assertTrue(scheduler.cancelled.contains(pastId));
        assertTrue(scheduler.cancelled.contains(noneId));
    }

    @Test
    public void clearingTheReminder_cancelsTheAlarm() {
        TaskEntity t = newTask("A");
        t.reminderAt = clock.nowMillis() + 3_600_000L;
        long id = save(t);
        TaskEntity edit = dao.getById(id);
        edit.reminderAt = null;
        save(edit);
        assertNull(scheduler.scheduled.get(id));
    }

    @Test
    public void completingATask_cancelsItsReminder_andReopeningRestoresIt() {
        TaskEntity t = newTask("A");
        t.reminderAt = clock.nowMillis() + 3_600_000L;
        long id = save(t);

        repository.setStatus(id, TaskStatus.COMPLETED, result -> assertTrue(result.isSuccess()));
        assertEquals(TaskStatus.COMPLETED, dao.rows.get(id).status);
        assertEquals(Long.valueOf(clock.nowMillis()), dao.rows.get(id).completedAt);
        assertNull(scheduler.scheduled.get(id));

        repository.setStatus(id, TaskStatus.PENDING, result -> assertTrue(result.isSuccess()));
        assertNull(dao.rows.get(id).completedAt);
        assertEquals(Long.valueOf(t.reminderAt), scheduler.scheduled.get(id));
    }

    @Test
    public void setStatus_onMissingTask_fails() {
        Result<?>[] outcome = new Result<?>[1];
        repository.setStatus(999, TaskStatus.COMPLETED, result -> outcome[0] = result);
        assertFalse(outcome[0].isSuccess());
    }

    @Test
    public void delete_removesTheRowAndCancelsTheAlarm() {
        TaskEntity t = newTask("A");
        t.reminderAt = clock.nowMillis() + 3_600_000L;
        long id = save(t);
        repository.delete(id, result -> assertTrue(result.isSuccess()));
        assertNull(dao.rows.get(id));
        assertNull(scheduler.scheduled.get(id));
    }

    @Test
    public void loadTask_unknownId_fails() {
        Result<?>[] outcome = new Result<?>[1];
        repository.loadTask(5, result -> outcome[0] = result);
        assertFalse(outcome[0].isSuccess());
    }
}
