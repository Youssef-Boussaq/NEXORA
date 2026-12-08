package com.nexora.app.feature.habits.ui;

import static com.nexora.app.feature.habits.TestHabits.TODAY;
import static com.nexora.app.feature.habits.TestHabits.TODAY_EPOCH;
import static com.nexora.app.feature.habits.TestHabits.daily;
import static com.nexora.app.feature.habits.TestHabits.interval;
import static com.nexora.app.feature.habits.TestHabits.weekly;
import static com.nexora.app.feature.habits.TestHabits.withTarget;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Observer;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.core.time.FakeClock;
import com.nexora.app.feature.habits.FakeHabitRepository;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.habits.domain.HabitCategory;
import com.nexora.app.feature.habits.domain.HabitFrequency;
import com.nexora.app.feature.habits.domain.HabitSchedule;
import com.nexora.app.feature.habits.domain.HabitValidationResult;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.DayOfWeek;
import java.util.List;

public class HabitEditorViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    private FakeHabitRepository repository;
    private HabitEditorViewModel viewModel;
    private boolean closed;
    private Integer message;

    @Before
    public void setUp() {
        repository = new FakeHabitRepository();
        viewModel = new HabitEditorViewModel(repository, FakeClock.mondayMorning());
        viewModel.getCloseEvents().observeForever((Observer<Event<Boolean>>) e -> closed |= e.getContentIfNotHandled() != null);
        viewModel.getMessages().observeForever((Observer<Event<Integer>>) e -> message = e.getContentIfNotHandled());
        viewModel.getForm().observeForever(f -> { });
        viewModel.getErrors().observeForever(e -> { });
    }

    private HabitForm form() {
        return viewModel.getForm().getValue();
    }

    @Test
    public void newHabit_defaultsToDailyStartingToday() {
        viewModel.start(0L);
        assertEquals(HabitFrequency.DAILY, form().frequency);
        assertEquals(HabitCategory.PERSONAL, form().category);
        assertEquals(TODAY_EPOCH, form().startDate);
        assertFalse(form().targetEnabled);
        assertFalse(viewModel.isEditing().getValue());
    }

    @Test
    public void save_withoutAName_showsAnErrorAndSavesNothing() {
        viewModel.start(0L);
        viewModel.save();
        assertEquals(HabitValidationResult.NameError.REQUIRED, viewModel.getErrors().getValue().name);
        assertTrue(repository.saved.isEmpty());
        assertFalse(closed);
    }

    @Test
    public void typingAName_clearsTheError() {
        viewModel.start(0L);
        viewModel.save();
        viewModel.setName("Meditate");
        assertTrue(viewModel.getErrors().getValue().isValid());
    }

    @Test
    public void save_aSimpleDailyHabit_storesTrimmedFields() {
        viewModel.start(0L);
        viewModel.setName("  Meditate  ");
        viewModel.setDescription(" ten minutes ");
        viewModel.setCategory(HabitCategory.HEALTH);
        viewModel.save();

        HabitEntity saved = repository.saved.get(0);
        assertEquals("Meditate", saved.name);
        assertEquals("ten minutes", saved.description);
        assertEquals(HabitCategory.HEALTH, saved.category);
        assertEquals(HabitFrequency.DAILY, saved.frequencyType);
        assertEquals(1, saved.targetCount);
        assertEquals("", saved.targetUnit);
        assertEquals(TODAY_EPOCH, saved.startDate);
        assertTrue(closed);
    }

    @Test
    public void save_aWeeklyHabit_keepsTheChosenWeekdays() {
        viewModel.start(0L);
        viewModel.setName("Gym");
        viewModel.setFrequency(HabitFrequency.WEEKLY_DAYS);
        viewModel.setDaysMask(HabitSchedule.dayBit(DayOfWeek.TUESDAY) | HabitSchedule.dayBit(DayOfWeek.THURSDAY));
        viewModel.save();
        HabitEntity saved = repository.saved.get(0);
        assertEquals(HabitFrequency.WEEKLY_DAYS, saved.frequencyType);
        assertEquals(10, saved.daysOfWeekMask);
    }

    @Test
    public void save_aWeeklyHabitWithNoDays_isRejected() {
        viewModel.start(0L);
        viewModel.setName("Gym");
        viewModel.setFrequency(HabitFrequency.WEEKLY_DAYS);
        viewModel.setDaysMask(0);
        viewModel.save();
        assertEquals(HabitValidationResult.ScheduleError.NO_WEEKDAYS, viewModel.getErrors().getValue().schedule);
        assertTrue(repository.saved.isEmpty());
    }

    @Test
    public void save_anIntervalHabit_storesTheGap_andRejectsAnInvalidOne() {
        viewModel.start(0L);
        viewModel.setName("Water plants");
        viewModel.setFrequency(HabitFrequency.INTERVAL);
        viewModel.setIntervalDays(null);
        viewModel.save();
        assertEquals(HabitValidationResult.ScheduleError.INTERVAL_INVALID, viewModel.getErrors().getValue().schedule);

        viewModel.setIntervalDays(3);
        viewModel.save();
        assertEquals(3, repository.saved.get(0).intervalDays);
    }

    @Test
    public void save_withADailyTarget_storesCountAndUnit() {
        viewModel.start(0L);
        viewModel.setName("Drink water");
        viewModel.setTargetEnabled(true);
        assertEquals(Integer.valueOf(2), form().targetCount); // a target of 1 would be pointless, so it starts at 2
        viewModel.setTargetCount(8);
        viewModel.setTargetUnit(" glasses ");
        viewModel.save();
        HabitEntity saved = repository.saved.get(0);
        assertEquals(8, saved.targetCount);
        assertEquals("glasses", saved.targetUnit);
    }

    @Test
    public void save_withAnInvalidTarget_isRejected_andTurningTheTargetOffIgnoresIt() {
        viewModel.start(0L);
        viewModel.setName("Drink water");
        viewModel.setTargetEnabled(true);
        viewModel.setTargetCount(null);
        viewModel.save();
        assertEquals(HabitValidationResult.TargetError.INVALID, viewModel.getErrors().getValue().target);

        viewModel.setTargetEnabled(false);
        viewModel.save();
        assertEquals(1, repository.saved.get(0).targetCount);
        assertEquals("", repository.saved.get(0).targetUnit);
    }

    @Test
    public void editing_loadsTheHabit_andKeepsItsIdentity() {
        HabitEntity existing = withTarget(weekly(7, "Read", -20, DayOfWeek.MONDAY, DayOfWeek.FRIDAY), 4);
        existing.targetUnit = "pages";
        existing.description = "evening";
        existing.createdAt = 42L;
        repository.setHabits(existing);

        viewModel.start(7L);
        assertTrue(viewModel.isEditing().getValue());
        assertEquals("Read", form().name);
        assertEquals(HabitFrequency.WEEKLY_DAYS, form().frequency);
        assertTrue(form().targetEnabled);
        assertEquals(Integer.valueOf(4), form().targetCount);

        viewModel.setName("Read more");
        viewModel.save();
        HabitEntity saved = repository.saved.get(0);
        assertEquals(7L, saved.id);
        assertEquals("uuid-7", saved.uuid);
        assertEquals(42L, saved.createdAt);
        assertEquals("Read more", saved.name);
        assertEquals(existing.startDate, saved.startDate);
    }

    @Test
    public void editing_aHabitWithoutATarget_showsTheTargetSwitchOff() {
        repository.setHabits(daily(8, "Plain", -5));
        viewModel.start(8L);
        assertFalse(form().targetEnabled);
    }

    @Test
    public void editing_anIntervalHabit_keepsItsGap() {
        repository.setHabits(interval(9, "Every four", -5, 4));
        viewModel.start(9L);
        assertEquals(HabitFrequency.INTERVAL, form().frequency);
        assertEquals(Integer.valueOf(4), form().intervalDays);
    }

    @Test
    public void archiveToggle_archivesAnActiveHabit_andRestoresAnArchivedOne() {
        repository.setHabits(daily(10, "Active", -5));
        viewModel.start(10L);
        viewModel.toggleArchived();
        assertEquals(List.of("10:true"), repository.archiveCalls);
        assertTrue(closed);
    }

    @Test
    public void archiveToggle_onAnArchivedHabit_restoresIt() {
        HabitEntity archived = daily(11, "Archived", -5);
        archived.isArchived = true;
        repository.setHabits(archived);
        viewModel.start(11L);
        assertTrue(viewModel.isArchived().getValue());
        viewModel.toggleArchived();
        assertEquals(List.of("11:false"), repository.archiveCalls);
    }

    @Test
    public void delete_removesTheHabitAndCloses() {
        repository.setHabits(daily(12, "Delete me", -5));
        viewModel.start(12L);
        viewModel.delete();
        assertEquals(List.of(12L), repository.deleted);
        assertTrue(closed);
    }

    @Test
    public void archiveAndDelete_doNothingForANewHabit() {
        viewModel.start(0L);
        viewModel.toggleArchived();
        viewModel.delete();
        assertTrue(repository.archiveCalls.isEmpty());
        assertTrue(repository.deleted.isEmpty());
    }

    @Test
    public void loadingAMissingHabit_closesWithAMessage() {
        viewModel.start(404L);
        assertTrue(closed);
        assertEquals(Integer.valueOf(R.string.error_habit_not_found), message);
    }

    @Test
    public void saveFailure_showsAMessage_andCanBeRetried() {
        viewModel.start(0L);
        viewModel.setName("Retry me");
        repository.failNextWrite = true;
        viewModel.save();
        assertEquals(Integer.valueOf(R.string.error_generic), message);
        assertFalse(closed);
        viewModel.save();
        assertTrue(closed);
    }

    @Test
    public void start_runsOnlyOnce_soRotationKeepsTheTypedText() {
        viewModel.start(0L);
        viewModel.setName("typed");
        viewModel.start(0L);
        assertEquals("typed", form().name);
    }

    @Test
    public void startDate_canBeChanged() {
        viewModel.start(0L);
        viewModel.setStartDate((int) TODAY.plusDays(3).toEpochDay());
        viewModel.setName("Later");
        viewModel.save();
        assertEquals((int) TODAY.plusDays(3).toEpochDay(), repository.saved.get(0).startDate);
    }
}
