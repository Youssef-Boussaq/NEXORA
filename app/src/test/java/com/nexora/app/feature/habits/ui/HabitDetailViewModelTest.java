package com.nexora.app.feature.habits.ui;

import static com.nexora.app.feature.habits.TestHabits.TODAY;
import static com.nexora.app.feature.habits.TestHabits.TODAY_EPOCH;
import static com.nexora.app.feature.habits.TestHabits.completion;
import static com.nexora.app.feature.habits.TestHabits.daily;
import static com.nexora.app.feature.habits.TestHabits.withTarget;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.feature.habits.FakeHabitRepository;
import com.nexora.app.feature.habits.domain.DayState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.LocalDate;
import java.time.YearMonth;

public class HabitDetailViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    private FakeHabitRepository repository;
    private MutableLiveData<LocalDate> today;
    private HabitDetailViewModel viewModel;
    private HabitDetailViewModel.State latest;
    private Integer message;

    @Before
    public void setUp() {
        repository = new FakeHabitRepository();
        today = new MutableLiveData<>(TODAY);
        repository.setHabits(daily(1, "Read", -40));
        repository.setCompletions(completion(1, -2, 1), completion(1, -1, 1), completion(1, 0, 1));
        viewModel = new HabitDetailViewModel(repository, today);
        viewModel.start(1L);
        viewModel.getState().observeForever((Observer<HabitDetailViewModel.State>) s -> latest = s);
        viewModel.getMessages().observeForever((Observer<Event<Integer>>) e -> message = e.getContentIfNotHandled());
    }

    @Test
    public void state_showsStatsForTheHabit() {
        assertNotNull(latest.habit);
        assertEquals(3, latest.stats.currentStreak);
        assertEquals(3, latest.stats.totalCompletions);
        assertEquals(7, latest.lastSevenDays.size());
        assertEquals(DayState.DONE, latest.lastSevenDays.get(6));
        assertEquals(YearMonth.of(2026, 3), latest.month);
    }

    @Test
    public void monthNavigation_movesBackAndForth_butNotPastTheCurrentMonth() {
        assertFalse(latest.canGoNext);
        assertTrue(latest.canGoPrevious);

        viewModel.showPreviousMonth();
        assertEquals(YearMonth.of(2026, 2), latest.month);
        assertTrue(latest.canGoNext);

        viewModel.showNextMonth();
        assertEquals(YearMonth.of(2026, 3), latest.month);
    }

    @Test
    public void previousMonth_stopsAtTheMonthTheHabitStarted() {
        // The habit started 40 days before 16 March, i.e. on 4 February.
        viewModel.showPreviousMonth();
        assertEquals(YearMonth.of(2026, 2), latest.month);
        assertFalse(latest.canGoPrevious);
    }

    @Test
    public void tappingAMissedDay_completesIt() {
        // 14 March (-2 is done); tap 10 March (-6), which was missed.
        LocalDate day = TODAY.minusDays(6);
        viewModel.onDayTapped(day, latest.habit, 0);
        boolean found = false;
        for (com.nexora.app.feature.habits.data.HabitCompletionEntity c : repository.completions.getValue()) {
            found |= c.date == day.toEpochDay() && c.count == 1;
        }
        assertTrue(found);
        assertEquals(4, latest.stats.totalCompletions);
    }

    @Test
    public void tappingADoneDay_clearsIt() {
        viewModel.onDayTapped(TODAY.minusDays(1), latest.habit, 1);
        assertEquals(2, latest.stats.totalCompletions);
        assertEquals(1, latest.stats.currentStreak); // yesterday is now a gap, so only today counts
        assertEquals(1, latest.stats.bestStreak);
    }

    @Test
    public void tappingADayOnACountedHabit_fillsTheWholeTarget() {
        repository.setHabits(withTarget(daily(1, "Water", -40), 4));
        repository.setCompletions();
        viewModel.onDayTapped(TODAY.minusDays(3), latest.habit, 0);
        assertEquals(4, repository.completions.getValue().get(0).count);
    }

    @Test
    public void tappingAFutureDay_isRefusedWithAMessage() {
        viewModel.onDayTapped(TODAY.plusDays(2), latest.habit, 0);
        assertEquals(Integer.valueOf(R.string.habit_day_not_editable), message);
        for (com.nexora.app.feature.habits.data.HabitCompletionEntity c : repository.completions.getValue()) {
            assertTrue(c.date <= TODAY_EPOCH);
        }
    }

    @Test
    public void aFailedWrite_showsAnError() {
        repository.failNextWrite = true;
        viewModel.onDayTapped(TODAY.minusDays(6), latest.habit, 0);
        assertEquals(Integer.valueOf(R.string.error_generic), message);
    }

    @Test
    public void whenTheHabitIsDeleted_theStateHasNoHabit() {
        repository.setHabits();
        assertNull(latest.habit);
    }

    @Test
    public void midnightRollover_updatesTheState() {
        today.setValue(TODAY.plusDays(1));
        assertEquals(TODAY.plusDays(1), latest.today);
        // The three completed days are now the three days before "today", which is still open:
        // the streak survives the new day until it is actually missed.
        assertEquals(3, latest.stats.currentStreak);
        assertEquals(DayState.PENDING, latest.lastSevenDays.get(6));
    }
}
