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
        @Override public List<TaskEntity> getOpenDueUpTo(int epochDay) { return new ArrayList<>(); }
        @Override public int countOpenInSeries(String series, long exceptId) {
            int n = 0;
            for (TaskEntity t : rows.values()) if (series.equals(t.recurrenceSeries) && t.id != exceptId && t.status.isOpen()) n++;
            return n;
        }
        @Override public List<TaskEntity> findPristineCopies(String series, long exceptId, long createdFrom) {
            List<TaskEntity> found = new ArrayList<>();
            for (TaskEntity t : rows.values()) {
                if (series.equals(t.recurrenceSeries) && t.id != exceptId && t.status == com.nexora.app.feature.tasks.domain.TaskStatus.PENDING
                        && t.createdAt >= createdFrom) found.add(t.copy());
            }
            return found;
        }
    }

    private static final class InMemorySubtaskDao implements SubtaskDao {
        final List<SubtaskEntity> rows = new ArrayList<>();
        long nextId = 1;
        @Override public List<SubtaskEntity> getForTask(long taskId) {
            List<SubtaskEntity> out = new ArrayList<>();
            for (SubtaskEntity s : rows) if (s.taskId == taskId) out.add(s.copy());
            out.sort((a, b) -> Integer.compare(a.sortOrder, b.sortOrder));
            return out;
        }
        @Override public LiveData<List<SubtaskCount>> observeCounts() { return new MutableLiveData<>(new ArrayList<>()); }
        @Override public long insert(SubtaskEntity s) { SubtaskEntity c = s.copy(); c.id = nextId++; rows.add(c); return c.id; }
        @Override public int deleteForTask(long taskId) { int before = rows.size(); rows.removeIf(s -> s.taskId == taskId); return before - rows.size(); }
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
    private InMemorySubtaskDao subtasks;
    private RecordingScheduler scheduler;
    private FakeClock clock;
    private DefaultTaskRepository repository;

    @Before
    public void setUp() {
        dao = new InMemoryTaskDao();
        subtasks = new InMemorySubtaskDao();
        scheduler = new RecordingScheduler();
        clock = FakeClock.mondayMorning();
        AppExecutors executors = new AppExecutors(new DirectExecutorService(), Runnable::run);
        repository = new DefaultTaskRepository(dao, new InMemoryCategoryDao(), subtasks, executors, clock, scheduler,
                com.nexora.app.core.database.TransactionRunner.direct());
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

    // ---- checklist and repeating tasks (Phase 12) ----

    private SubtaskEntity item(String title, boolean done) {
        SubtaskEntity s = new SubtaskEntity();
        s.title = title;
        s.isDone = done;
        return s;
    }

    private long saveWith(TaskEntity task, List<SubtaskEntity> items) {
        long[] id = {0};
        repository.save(task, items, result -> {
            assertTrue(result.isSuccess());
            id[0] = result.getValue();
        });
        return id[0];
    }

    private void complete(long id) {
        repository.setStatus(id, com.nexora.app.feature.tasks.domain.TaskStatus.COMPLETED, result -> assertTrue(result.isSuccess()));
    }

    private void reopen(long id) {
        repository.setStatus(id, com.nexora.app.feature.tasks.domain.TaskStatus.PENDING, result -> assertTrue(result.isSuccess()));
    }

    private TaskEntity repeating(String title, com.nexora.app.feature.tasks.domain.RecurrenceType type) {
        TaskEntity t = newTask(title);
        t.recurrenceType = type;
        t.dueDate = (int) clock.today().toEpochDay();
        return t;
    }

    private List<TaskEntity> open(String title) {
        List<TaskEntity> found = new ArrayList<>();
        for (TaskEntity t : dao.rows.values()) if (t.title.equals(title) && t.status.isOpen()) found.add(t);
        return found;
    }

    @Test
    public void checklist_isSavedInOrder_andReplacedOnTheNextSave() {
        long id = saveWith(newTask("Trip"), java.util.Arrays.asList(item("Passport", false), item("Tickets", true)));
        List<SubtaskEntity> saved = subtasks.getForTask(id);
        assertEquals(2, saved.size());
        assertEquals("Passport", saved.get(0).title);
        assertEquals(0, saved.get(0).sortOrder);
        assertEquals(1, saved.get(1).sortOrder);
        assertTrue(saved.get(1).isDone);
        assertEquals(id, saved.get(0).taskId);

        TaskEntity again = dao.getById(id);
        saveWith(again, java.util.Collections.singletonList(item("Only this", false)));
        assertEquals(1, subtasks.getForTask(id).size());
        assertEquals("Only this", subtasks.getForTask(id).get(0).title);
    }

    @Test
    public void saveWithoutAChecklist_keepsTheOldOne() {
        long id = saveWith(newTask("Trip"), java.util.Collections.singletonList(item("Passport", false)));
        TaskEntity again = dao.getById(id);
        again.title = "Trip 2";
        save(again); // the plain save leaves the checklist alone
        assertEquals(1, subtasks.getForTask(id).size());
    }

    @Test
    public void completingARepeatingTask_createsTheNextOne_withAResetChecklist() {
        long id = saveWith(repeating("Water plants", com.nexora.app.feature.tasks.domain.RecurrenceType.DAILY),
                java.util.Arrays.asList(item("Balcony", true), item("Kitchen", false)));
        complete(id);

        List<TaskEntity> next = open("Water plants");
        assertEquals(1, next.size());
        TaskEntity copy = next.get(0);
        assertEquals(clock.today().plusDays(1).toEpochDay(), (long) copy.dueDate);
        assertEquals(dao.getById(id).uuid, copy.recurrenceSeries);
        assertTrue(!copy.uuid.isEmpty() && !copy.uuid.equals(dao.getById(id).uuid));
        List<SubtaskEntity> items = subtasks.getForTask(copy.id);
        assertEquals(2, items.size());
        assertTrue(items.stream().noneMatch(i -> i.isDone)); // starts again
        assertTrue(dao.getById(id).status == com.nexora.app.feature.tasks.domain.TaskStatus.COMPLETED);
    }

    @Test
    public void aTaskThatDoesNotRepeat_isJustCompleted() {
        long id = save(newTask("Once"));
        complete(id);
        assertEquals(1, dao.rows.size());
    }

    @Test
    public void completingThroughSave_alsoCreatesTheNextOne() {
        long id = save(repeating("Report", com.nexora.app.feature.tasks.domain.RecurrenceType.WEEKLY));
        TaskEntity edited = dao.getById(id);
        edited.status = com.nexora.app.feature.tasks.domain.TaskStatus.COMPLETED;
        save(edited);
        assertEquals(1, open("Report").size());
        assertEquals(clock.today().plusWeeks(1).toEpochDay(), (long) open("Report").get(0).dueDate);
    }

    @Test
    public void untickingACompletedRepeatingTask_removesTheCopyItMade() {
        long id = save(repeating("Water plants", com.nexora.app.feature.tasks.domain.RecurrenceType.DAILY));
        complete(id);
        assertEquals(1, open("Water plants").size());
        reopen(id);
        assertEquals(1, open("Water plants").size()); // only the reopened one
        assertEquals(id, open("Water plants").get(0).id);
        complete(id);
        assertEquals(1, open("Water plants").size()); // ticked again: still exactly one next copy
        assertTrue(open("Water plants").get(0).id != id);
    }

    @Test
    public void untickingKeepsACopyTheUserAlreadyTouched() {
        long id = save(repeating("Water plants", com.nexora.app.feature.tasks.domain.RecurrenceType.DAILY));
        complete(id);
        TaskEntity copy = open("Water plants").get(0);
        copy.status = com.nexora.app.feature.tasks.domain.TaskStatus.IN_PROGRESS; // started working on it
        dao.update(copy);
        reopen(id);
        assertEquals(2, open("Water plants").size());
    }

    @Test
    public void aRepeatingTaskKeepsOneOpenCopyAtATime() {
        long id = save(repeating("Water plants", com.nexora.app.feature.tasks.domain.RecurrenceType.DAILY));
        complete(id);
        TaskEntity second = open("Water plants").get(0);
        complete(second.id);
        assertEquals(1, open("Water plants").size());
        assertEquals(clock.today().plusDays(1).toEpochDay() + 1, (long) open("Water plants").get(0).dueDate);
    }

    @Test
    public void theNextCopy_getsItsOwnReminder() {
        TaskEntity task = repeating("Pills", com.nexora.app.feature.tasks.domain.RecurrenceType.DAILY);
        task.startTime = 20 * 60;
        task.reminderAt = clock.nowMillis() + 3_600_000L; // later today
        long id = save(task);
        scheduler.scheduled.clear();
        complete(id);
        TaskEntity copy = open("Pills").get(0);
        assertTrue(copy.reminderAt != null && copy.reminderAt > clock.nowMillis());
        assertEquals(copy.reminderAt, scheduler.scheduled.get(copy.id));
        assertTrue("the completed one has no alarm", !scheduler.scheduled.containsKey(id));
    }
}
