package com.nexora.app.feature.habits;

import static com.nexora.app.feature.habits.TestHabits.TODAY;
import static com.nexora.app.feature.habits.TestHabits.TODAY_EPOCH;
import static com.nexora.app.feature.habits.TestHabits.daily;
import static com.nexora.app.feature.habits.TestHabits.interval;
import static com.nexora.app.feature.habits.TestHabits.weekly;
import static com.nexora.app.feature.habits.TestHabits.withTarget;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.nexora.app.R;
import com.nexora.app.core.time.FakeClock;
import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.habits.domain.DayState;
import com.nexora.app.feature.habits.domain.HabitListItem;
import com.nexora.app.feature.habits.domain.HabitReminderPlanner;
import com.nexora.app.feature.habits.domain.HabitRowModel;
import com.nexora.app.feature.habits.domain.YearHeatmap;
import com.nexora.app.feature.habits.ui.HabitDetailViewModel;
import com.nexora.app.feature.habits.ui.HabitEditorViewModel;
import com.nexora.app.feature.habits.ui.HabitsUiState;
import com.nexora.app.feature.habits.ui.HabitsViewModel;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

/** Habits+: reminders, the year view, notes and adding several at once. */
public class HabitsPlusTest {

    private static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    private static long at(LocalDate day, int hour, int minute) {
        return day.atTime(hour, minute).atZone(ZONE).toInstant().toEpochMilli();
    }

    private static HabitEntity withReminder(HabitEntity habit, int hour, int minute) {
        habit.reminderTime = hour * 60 + minute;
        return habit;
    }

    // ---- when the reminder rings ----

    @Test
    public void noReminder_orArchived_meansNothingIsPlanned() {
        assertNull(HabitReminderPlanner.nextReminderAt(daily(1, "Read", -5), at(TODAY, 9, 0), ZONE));
        HabitEntity archived = withReminder(daily(1, "Read", -5), 20, 0);
        archived.isArchived = true;
        assertNull(HabitReminderPlanner.nextReminderAt(archived, at(TODAY, 9, 0), ZONE));
    }

    @Test
    public void daily_ringsTodayIfTheTimeIsAhead_otherwiseTomorrow() {
        HabitEntity habit = withReminder(daily(1, "Read", -5), 20, 0);
        assertEquals(at(TODAY, 20, 0), (long) HabitReminderPlanner.nextReminderAt(habit, at(TODAY, 9, 0), ZONE));
        assertEquals(at(TODAY.plusDays(1), 20, 0), (long) HabitReminderPlanner.nextReminderAt(habit, at(TODAY, 21, 0), ZONE));
        // exactly at the time: that moment has passed, so the next one counts
        assertEquals(at(TODAY.plusDays(1), 20, 0), (long) HabitReminderPlanner.nextReminderAt(habit, at(TODAY, 20, 0), ZONE));
    }

    @Test
    public void weeklyHabit_ringsOnlyOnItsDays() {
        HabitEntity habit = withReminder(weekly(1, "Gym", -30, DayOfWeek.TUESDAY, DayOfWeek.FRIDAY), 7, 30);
        assertEquals(at(TODAY.plusDays(1), 7, 30), (long) HabitReminderPlanner.nextReminderAt(habit, at(TODAY, 12, 0), ZONE)); // Tue
        assertEquals(at(TODAY.plusDays(4), 7, 30), (long) HabitReminderPlanner.nextReminderAt(habit, at(TODAY.plusDays(1), 12, 0), ZONE)); // Fri
        assertEquals(at(TODAY.plusDays(8), 7, 30), (long) HabitReminderPlanner.nextReminderAt(habit, at(TODAY.plusDays(4), 12, 0), ZONE)); // next Tue
    }

    @Test
    public void intervalHabit_ringsEveryNthDay_fromItsStart() {
        HabitEntity habit = withReminder(interval(1, "Floss", 0, 3), 21, 0); // due today, +3, +6
        assertEquals(at(TODAY, 21, 0), (long) HabitReminderPlanner.nextReminderAt(habit, at(TODAY, 8, 0), ZONE));
        assertEquals(at(TODAY.plusDays(3), 21, 0), (long) HabitReminderPlanner.nextReminderAt(habit, at(TODAY, 22, 0), ZONE));
    }

    @Test
    public void aHabitThatStartsLater_ringsFirstOnItsStartDay() {
        HabitEntity habit = withReminder(daily(1, "Later", 5), 8, 0);
        assertEquals(at(TODAY.plusDays(5), 8, 0), (long) HabitReminderPlanner.nextReminderAt(habit, at(TODAY, 9, 0), ZONE));
    }

    @Test
    public void aReminder_ringsOnlyWhenTheHabitIsDueAndNotDone() {
        HabitEntity read = daily(1, "Read", -5);
        assertTrue(HabitReminderPlanner.shouldNotify(read, TODAY, 0));
        assertFalse(HabitReminderPlanner.shouldNotify(read, TODAY, 1));
        HabitEntity water = withTarget(daily(2, "Water", -5), 3);
        assertTrue(HabitReminderPlanner.shouldNotify(water, TODAY, 2));
        assertFalse(HabitReminderPlanner.shouldNotify(water, TODAY, 3));
        assertFalse(HabitReminderPlanner.shouldNotify(weekly(3, "Gym", -5, DayOfWeek.TUESDAY), TODAY, 0)); // not due on Monday
        HabitEntity archived = daily(4, "Old", -5);
        archived.isArchived = true;
        assertFalse(HabitReminderPlanner.shouldNotify(archived, TODAY, 0));
    }

    // ---- the year view ----

    @Test
    public void yearGrid_is53WeeksOfSevenDays_endingWithThisWeek() {
        YearHeatmap.Cell[][] grid = YearHeatmap.build(daily(1, "Read", -400), new HashMap<>(), TODAY);
        assertEquals(53, grid.length);
        assertEquals(7, grid[0].length);
        assertEquals(DayOfWeek.MONDAY, grid[0][0].date.getDayOfWeek());
        assertEquals(DayOfWeek.MONDAY, grid[52][0].date.getDayOfWeek());
        assertEquals(TODAY, grid[52][0].date); // 2026-03-16 is a Monday
        assertEquals(TODAY.minusWeeks(52), grid[0][0].date);
        assertEquals(TODAY.plusDays(6), grid[52][6].date);
    }

    @Test
    public void yearGrid_marksEveryDayLikeTheCalendarDoes() {
        HabitEntity habit = daily(1, "Read", -10); // started 10 days ago
        Map<Integer, Integer> counts = TestHabits.done(-3, -2, 0);
        YearHeatmap.Cell[][] grid = YearHeatmap.build(habit, counts, TODAY);
        assertEquals(DayState.DONE, grid[52][0].state);       // today, done
        assertEquals(DayState.FUTURE, grid[52][1].state);     // tomorrow
        assertEquals(DayState.MISSED, grid[51][6].state);     // yesterday (Sunday), not done
        assertEquals(DayState.DONE, grid[51][5].state);       // two days ago
        assertEquals(DayState.NOT_SCHEDULED, grid[0][0].state); // before the habit started
    }

    @Test
    public void yearGrid_showsPartialProgress_andPendingToday() {
        HabitEntity water = withTarget(daily(1, "Water", -10), 4);
        Map<Integer, Integer> counts = new HashMap<>();
        counts.put((int) (TODAY_EPOCH - 1), 2);
        YearHeatmap.Cell[][] grid = YearHeatmap.build(water, counts, TODAY);
        assertEquals(DayState.PARTIAL, grid[51][6].state);
        assertEquals(2, grid[51][6].count);
        assertEquals(DayState.PENDING, grid[52][0].state);
    }

    @Test
    public void yearGrid_leavesOutTheDaysAWeeklyHabitIsNotDue() {
        HabitEntity gym = weekly(1, "Gym", -100, DayOfWeek.TUESDAY);
        YearHeatmap.Cell[][] grid = YearHeatmap.build(gym, new HashMap<>(), TODAY);
        assertEquals(DayState.NOT_SCHEDULED, grid[40][0].state); // a Monday
        assertEquals(DayState.MISSED, grid[40][1].state);        // the Tuesday
    }

    // ---- adding several at once ----

    private FakeHabitRepository repository;
    private HabitsViewModel habits;
    private HabitsUiState latest;
    private Integer message;

    private void startList() {
        repository = new FakeHabitRepository();
        repository.setHabits(daily(1, "Read", -10), withTarget(daily(2, "Water", -10), 3),
                weekly(3, "Gym", -10, DayOfWeek.TUESDAY));
        habits = new HabitsViewModel(repository, new MutableLiveData<>(TODAY));
        habits.getState().observeForever(s -> latest = s);
        habits.getMessages().observeForever(e -> message = e.getContentIfNotHandled());
    }

    private HabitRowModel row(String name) {
        for (HabitListItem item : latest.items) {
            if (item.row != null && item.row.habit.name.equals(name)) return item.row;
        }
        throw new AssertionError("no row " + name);
    }

    private int todayCount(long habitId) {
        for (HabitCompletionEntity c : repository.completions.getValue()) {
            if (c.habitId == habitId && c.date == TODAY_EPOCH) return c.count;
        }
        return 0;
    }

    @Test
    public void addAmount_addsToWhatIsThere_cappedAtTheTarget() {
        startList();
        habits.addAmount(row("Water"), 2);
        assertEquals(2, todayCount(2));
        habits.addAmount(row("Water"), 5);
        assertEquals(3, todayCount(2)); // never above the target
    }

    @Test
    public void addAmount_ignoresNonsense_andDaysTheHabitIsNotDue() {
        startList();
        habits.addAmount(row("Water"), 0);
        habits.addAmount(row("Water"), -4);
        assertEquals(0, todayCount(2));
        habits.addAmount(row("Gym"), 1); // Tuesday-only habit on a Monday
        assertEquals(Integer.valueOf(R.string.habit_not_due_today), message);
        assertEquals(0, todayCount(3));
    }

    // ---- notes ----

    private HabitDetailViewModel detail() {
        repository = new FakeHabitRepository();
        repository.setHabits(daily(1, "Read", -10));
        HabitDetailViewModel vm = new HabitDetailViewModel(repository, new MutableLiveData<>(TODAY));
        vm.start(1L);
        vm.getState().observeForever(s -> { });
        vm.getMessages().observeForever(e -> message = e.getContentIfNotHandled());
        return vm;
    }

    @Test
    public void aNote_needsADayWithProgress() {
        HabitDetailViewModel vm = detail();
        message = null;
        vm.saveNote(TODAY, 0, "tired");
        assertEquals(Integer.valueOf(R.string.habit_note_needs_checkin), message);
        assertTrue(repository.notes.isEmpty());
    }

    @Test
    public void aNote_isSaved_andLimitedToTwoHundredCharacters() {
        HabitDetailViewModel vm = detail();
        vm.saveNote(TODAY, 1, "  ran 5 km  ");
        assertEquals(Integer.valueOf(R.string.habit_note_saved), message);
        assertEquals("1:" + TODAY_EPOCH + ":  ran 5 km  ", repository.notes.get(0)); // trimming is the repository's job

        message = null;
        vm.saveNote(TODAY, 1, new String(new char[201]).replace('\0', 'x'));
        assertEquals(Integer.valueOf(R.string.habit_note_too_long), message);
        assertEquals(1, repository.notes.size());

        vm.saveNote(TODAY, 1, new String(new char[200]).replace('\0', 'x'));
        assertEquals(2, repository.notes.size());
    }

    @Test
    public void aFailedNote_saysSo() {
        HabitDetailViewModel vm = detail();
        repository.failNextWrite = true;
        vm.saveNote(TODAY, 1, "x");
        assertEquals(Integer.valueOf(R.string.error_generic), message);
    }

    @Test
    public void theDetail_carriesTheYearAndTheNotes() {
        repository = new FakeHabitRepository();
        repository.setHabits(daily(1, "Read", -10));
        HabitCompletionEntity record = new HabitCompletionEntity();
        record.habitId = 1;
        record.date = (int) TODAY_EPOCH - 1;
        record.count = 1;
        record.note = "good day";
        HabitCompletionEntity other = new HabitCompletionEntity();
        other.habitId = 2; // another habit's note must not show
        other.date = (int) TODAY_EPOCH;
        other.count = 1;
        other.note = "not mine";
        repository.setCompletions(record, other);
        HabitDetailViewModel vm = new HabitDetailViewModel(repository, new MutableLiveData<>(TODAY));
        vm.start(1L);
        HabitDetailViewModel.State[] state = new HabitDetailViewModel.State[1];
        vm.getState().observeForever(s -> state[0] = s);
        assertNotNull(state[0]);
        assertEquals(53, state[0].year.length);
        assertEquals(1, state[0].notes.size());
        assertEquals("good day", state[0].notes.get((int) TODAY_EPOCH - 1));
    }

    // ---- the editor ----

    private HabitEditorViewModel editor() {
        repository = new FakeHabitRepository();
        HabitEditorViewModel vm = new HabitEditorViewModel(repository, FakeClock.mondayMorning());
        vm.getForm().observeForever(f -> { });
        vm.getErrors().observeForever(e -> { });
        vm.getCloseEvents().observeForever(e -> { });
        return vm;
    }

    @Test
    public void theEditor_savesTheReminderTime_onlyWhenTheReminderIsOn() {
        HabitEditorViewModel vm = editor();
        vm.start(0L);
        vm.setName("Read");
        vm.setReminderTime(7 * 60 + 30);
        vm.save();
        assertNull(repository.saved.get(0).reminderTime); // switched off: no time is kept

        vm = editor();
        vm.start(0L);
        vm.setName("Read");
        vm.setReminderEnabled(true);
        vm.setReminderTime(7 * 60 + 30);
        vm.save();
        assertEquals(Integer.valueOf(450), repository.saved.get(0).reminderTime);
    }

    @Test
    public void theEditor_loadsAnExistingReminder() {
        HabitEditorViewModel vm = editor();
        repository.setHabits(withReminder(daily(5, "Stretch", -3), 6, 15));
        vm.start(5L);
        assertTrue(vm.getForm().getValue().reminderEnabled);
        assertEquals(6 * 60 + 15, vm.getForm().getValue().reminderTime);

        vm = editor();
        repository.setHabits(daily(6, "Plain", -3));
        vm.start(6L);
        assertFalse(vm.getForm().getValue().reminderEnabled);
    }

    @Test
    public void habitContent_includesTheReminder() {
        HabitEntity a = daily(1, "A", 0);
        HabitEntity b = a.copy();
        assertTrue(a.sameContent(b));
        b.reminderTime = 600;
        assertFalse(a.sameContent(b));
        assertEquals(Integer.valueOf(600), b.copy().reminderTime);
    }
}
