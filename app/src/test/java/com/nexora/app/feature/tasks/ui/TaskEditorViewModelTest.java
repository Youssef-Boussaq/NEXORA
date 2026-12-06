package com.nexora.app.feature.tasks.ui;

import static com.nexora.app.feature.tasks.TestTasks.TODAY;
import static com.nexora.app.feature.tasks.TestTasks.TODAY_EPOCH;
import static com.nexora.app.feature.tasks.TestTasks.task;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Observer;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.core.time.FakeClock;
import com.nexora.app.feature.tasks.FakeTaskRepository;
import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.domain.ReminderOffset;
import com.nexora.app.feature.tasks.domain.ReminderPlanner;
import com.nexora.app.feature.tasks.domain.TaskPriority;
import com.nexora.app.feature.tasks.domain.TaskStatus;
import com.nexora.app.feature.tasks.domain.TaskValidationResult;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class TaskEditorViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    private FakeTaskRepository repository;
    private FakeClock clock;
    private TaskEditorViewModel viewModel;
    private boolean closed;
    private Integer message;

    @Before
    public void setUp() {
        repository = new FakeTaskRepository();
        clock = FakeClock.mondayMorning(); // 2026-03-16 09:00 in Africa/Casablanca
        viewModel = new TaskEditorViewModel(repository, clock);
        viewModel.getCloseEvents().observeForever((Observer<Event<Boolean>>) e -> closed |= e.getContentIfNotHandled() != null);
        viewModel.getMessages().observeForever((Observer<Event<Integer>>) e -> message = e.getContentIfNotHandled());
        // Keep the category source and the validation errors active, as the screen does.
        viewModel.getErrors().observeForever(errors -> { });
        viewModel.getForm().observeForever(form -> { });
        viewModel.getCategories().observeForever(categories -> viewModel.onCategoriesLoaded(categories));
    }

    private TaskForm form() {
        return viewModel.getForm().getValue();
    }

    @Test
    public void newTask_defaultsToTodayMediumPriorityAndFirstCategory() {
        viewModel.start(0L);
        assertEquals(Integer.valueOf(TODAY_EPOCH), form().dueDate);
        assertEquals(TaskPriority.MEDIUM, form().priority);
        assertEquals(1L, form().categoryId); // "Personal", the first category
        assertFalse(viewModel.isEditing().getValue());
    }

    @Test
    public void save_withoutTitle_showsAnErrorAndSavesNothing() {
        viewModel.start(0L);
        viewModel.save();
        assertEquals(TaskValidationResult.TitleError.REQUIRED, viewModel.getErrors().getValue().title);
        assertTrue(repository.saved.isEmpty());
        assertFalse(closed);
    }

    @Test
    public void editingTheTitle_clearsItsError() {
        viewModel.start(0L);
        viewModel.save();
        viewModel.setTitle("Buy milk");
        assertTrue(viewModel.getErrors().getValue().isValid());
    }

    @Test
    public void save_validTask_storesTrimmedFieldsAndCloses() {
        viewModel.start(0L);
        viewModel.setTitle("  Buy milk  ");
        viewModel.setDescription(" two litres ");
        viewModel.setPriority(TaskPriority.HIGH);
        viewModel.setStartTime(18 * 60);
        viewModel.save();

        assertEquals(1, repository.saved.size());
        TaskEntity saved = repository.saved.get(0);
        assertEquals("Buy milk", saved.title);
        assertEquals("two litres", saved.description);
        assertEquals(TaskPriority.HIGH, saved.priority);
        assertEquals(Integer.valueOf(18 * 60), saved.startTime);
        assertEquals(1L, saved.categoryId);
        assertEquals(TaskStatus.PENDING, saved.status);
        assertNull(saved.reminderAt);
        assertTrue(closed);
    }

    @Test
    public void save_withFutureReminder_computesTheReminderTime() {
        viewModel.start(0L);
        viewModel.setTitle("Call dentist");
        viewModel.setStartTime(18 * 60);
        viewModel.setReminderEnabled(true);
        viewModel.setReminderOffset(ReminderOffset.HOUR_1);
        viewModel.save();

        long expected = ReminderPlanner.computeReminderAt(TODAY_EPOCH, 18 * 60, ReminderOffset.HOUR_1, clock.zone());
        assertEquals(Long.valueOf(expected), repository.saved.get(0).reminderAt);
    }

    @Test
    public void save_withReminderInThePast_isRejected() {
        viewModel.start(0L);
        viewModel.setTitle("Too late");
        viewModel.setStartTime(8 * 60); // 08:00 has already passed at 09:00
        viewModel.setReminderEnabled(true);
        viewModel.save();
        assertEquals(TaskValidationResult.ReminderError.IN_PAST, viewModel.getErrors().getValue().reminder);
        assertTrue(repository.saved.isEmpty());
    }

    @Test
    public void clearingTheDueDate_alsoTurnsTheReminderOff() {
        viewModel.start(0L);
        viewModel.setReminderEnabled(true);
        assertTrue(form().reminderEnabled);
        viewModel.setDueDate(null);
        assertFalse(form().reminderEnabled);
        viewModel.setReminderEnabled(true); // cannot be turned on again without a date
        assertFalse(form().reminderEnabled);
    }

    @Test
    public void editingAnExistingTask_loadsItAndKeepsItsIdentity() {
        TaskEntity existing = task(7, "Existing", 3, TaskPriority.URGENT);
        existing.description = "details";
        existing.createdAt = 42L;
        repository.setTasks(existing);

        viewModel.start(7L);

        assertTrue(viewModel.isEditing().getValue());
        assertEquals("Existing", form().title);
        assertEquals(TaskPriority.URGENT, form().priority);

        viewModel.setTitle("Renamed");
        viewModel.save();
        TaskEntity saved = repository.saved.get(0);
        assertEquals(7L, saved.id);
        assertEquals("uuid-7", saved.uuid);
        assertEquals(42L, saved.createdAt);
        assertEquals("Renamed", saved.title);
    }

    @Test
    public void editingATaskWithAnOldReminder_isNotBlockedByThePassedReminderTime() {
        TaskEntity existing = task(8, "Old reminder", 0);
        existing.startTime = 8 * 60;
        existing.reminderAt = ReminderPlanner.computeReminderAt(TODAY_EPOCH, 8 * 60, ReminderOffset.AT_TIME, clock.zone());
        repository.setTasks(existing); // reminder was at 08:00, it is now 09:00

        viewModel.start(8L);
        assertTrue(form().reminderEnabled);
        viewModel.setTitle("Only the title changed");
        viewModel.save();

        assertTrue(viewModel.getErrors().getValue().isValid());
        assertEquals(1, repository.saved.size());
        assertEquals(existing.reminderAt, repository.saved.get(0).reminderAt);
    }

    @Test
    public void completingATaskFromTheEditor_setsCompletedAt() {
        repository.setTasks(task(9, "Finish me", 0));
        viewModel.start(9L);
        viewModel.setStatus(TaskStatus.COMPLETED);
        viewModel.save();
        TaskEntity saved = repository.saved.get(0);
        assertEquals(TaskStatus.COMPLETED, saved.status);
        assertEquals(Long.valueOf(clock.nowMillis()), saved.completedAt);
    }

    @Test
    public void reopeningACompletedTask_clearsCompletedAt() {
        TaskEntity done = task(10, "Done", 0, TaskStatus.COMPLETED);
        done.completedAt = 123L;
        repository.setTasks(done);
        viewModel.start(10L);
        viewModel.setStatus(TaskStatus.PENDING);
        viewModel.save();
        assertNull(repository.saved.get(0).completedAt);
    }

    @Test
    public void loadingAMissingTask_closesWithAMessage() {
        viewModel.start(404L);
        assertTrue(closed);
        assertEquals(Integer.valueOf(R.string.error_task_not_found), message);
    }

    @Test
    public void saveFailure_showsAMessageAndStaysOpen() {
        viewModel.start(0L);
        viewModel.setTitle("Will fail");
        repository.failNextWrite = true;
        viewModel.save();
        assertEquals(Integer.valueOf(R.string.error_generic), message);
        assertFalse(closed);
        viewModel.save(); // the user can try again
        assertTrue(closed);
    }

    @Test
    public void delete_removesTheTaskAndCloses() {
        repository.setTasks(task(11, "Delete me", 0));
        viewModel.start(11L);
        viewModel.delete();
        assertEquals(java.util.List.of(11L), repository.deleted);
        assertTrue(closed);
    }

    @Test
    public void delete_onANewTask_doesNothing() {
        viewModel.start(0L);
        viewModel.delete();
        assertTrue(repository.deleted.isEmpty());
        assertNotNull(form());
    }

    @Test
    public void start_runsOnlyOnce_soRotationDoesNotResetTheForm() {
        viewModel.start(0L);
        viewModel.setTitle("typed by user");
        viewModel.start(0L);
        assertEquals("typed by user", form().title);
    }

    @Test
    public void today_comesFromTheInjectedClock() {
        assertEquals(TODAY, viewModel.today());
    }
}
