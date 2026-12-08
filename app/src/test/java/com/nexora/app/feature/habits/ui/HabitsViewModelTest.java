package com.nexora.app.feature.habits.ui;

import static com.nexora.app.feature.habits.TestHabits.TODAY;
import static com.nexora.app.feature.habits.TestHabits.TODAY_EPOCH;
import static com.nexora.app.feature.habits.TestHabits.completion;
import static com.nexora.app.feature.habits.TestHabits.daily;
import static com.nexora.app.feature.habits.TestHabits.weekly;
import static com.nexora.app.feature.habits.TestHabits.withTarget;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.feature.habits.FakeHabitRepository;
import com.nexora.app.feature.habits.domain.HabitListItem;
import com.nexora.app.feature.habits.domain.HabitRowModel;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class HabitsViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    private FakeHabitRepository repository;
    private MutableLiveData<LocalDate> today;
    private HabitsViewModel viewModel;
    private HabitsUiState latest;
    private Integer latestMessage;

    @Before
    public void setUp() {
        repository = new FakeHabitRepository();
        today = new MutableLiveData<>(TODAY);
        repository.setHabits(
                daily(1, "Read", -10),
                withTarget(daily(2, "Water", -10), 3),
                weekly(3, "Gym", -10, DayOfWeek.TUESDAY));
        viewModel = new HabitsViewModel(repository, today);
        viewModel.getState().observeForever((Observer<HabitsUiState>) s -> latest = s);
        viewModel.getMessages().observeForever((Observer<Event<Integer>>) e -> latestMessage = e.getContentIfNotHandled());
    }

    private HabitRowModel row(String name) {
        for (HabitListItem item : latest.items) {
            if (item.row != null && item.row.habit.name.equals(name)) return item.row;
        }
        throw new AssertionError("no row " + name);
    }

    private List<Integer> countsToday() {
        List<Integer> out = new ArrayList<>();
        for (com.nexora.app.feature.habits.data.HabitCompletionEntity c : repository.completions.getValue()) {
            if (c.date == TODAY_EPOCH) out.add(c.count);
        }
        return out;
    }

    @Test
    public void initialState_listsHabitsAndSummary() {
        assertNotNull(latest);
        assertTrue(latest.hasAnyHabits);
        assertEquals(3, latest.summary.activeHabits);
        assertEquals(2, latest.summary.dueToday);
        assertEquals(0, latest.summary.doneToday);
        assertFalse(latest.showArchived);
    }

    @Test
    public void tappingCheck_onASimpleHabit_completesThenUndoes() {
        viewModel.onCheckTapped(row("Read"));
        assertEquals(List.of(1), countsToday());
        assertTrue(row("Read").doneToday);
        assertEquals(1, latest.summary.doneToday);

        viewModel.onCheckTapped(row("Read"));
        assertTrue(countsToday().isEmpty());
        assertFalse(row("Read").doneToday);
    }

    @Test
    public void tappingCheck_onACountedHabit_addsOneUntilDoneThenUndoes() {
        viewModel.onCheckTapped(row("Water"));
        viewModel.onCheckTapped(row("Water"));
        assertEquals(2, row("Water").todayCount);
        assertFalse(row("Water").doneToday);

        viewModel.onCheckTapped(row("Water"));
        assertTrue(row("Water").doneToday);

        viewModel.onCheckTapped(row("Water")); // done -> undo
        assertEquals(0, row("Water").todayCount);
    }

    @Test
    public void tappingCheck_onAHabitNotDueToday_explainsInsteadOfRecording() {
        viewModel.onCheckTapped(row("Gym")); // Gym is a Tuesday habit, today is Monday
        assertTrue(countsToday().isEmpty());
        assertEquals(Integer.valueOf(R.string.habit_not_due_today), latestMessage);
    }

    @Test
    public void tappingCheck_failure_showsAnError() {
        repository.failNextWrite = true;
        viewModel.onCheckTapped(row("Read"));
        assertEquals(Integer.valueOf(R.string.error_generic), latestMessage);
    }

    @Test
    public void archivedHabits_areHiddenUntilRequested() {
        viewModel.setArchived(1, true);
        assertEquals(List.of("1:true"), repository.archiveCalls);
        assertEquals(Integer.valueOf(R.string.habit_archived), latestMessage);
        assertEquals(2, latest.summary.activeHabits);

        boolean archivedVisible = false;
        for (HabitListItem item : latest.items) archivedVisible |= item.section == HabitListItem.Section.ARCHIVED;
        assertFalse(archivedVisible);

        viewModel.toggleShowArchived();
        assertTrue(latest.showArchived);
        for (HabitListItem item : latest.items) archivedVisible |= item.section == HabitListItem.Section.ARCHIVED;
        assertTrue(archivedVisible);
    }

    @Test
    public void restoring_confirmsWithAMessage() {
        viewModel.setArchived(1, false);
        assertEquals(Integer.valueOf(R.string.habit_restored), latestMessage);
    }

    @Test
    public void deleting_reportsSuccessAndFailure() {
        viewModel.deleteHabit(2);
        assertEquals(List.of(2L), repository.deleted);
        assertEquals(Integer.valueOf(R.string.habit_deleted), latestMessage);

        repository.failNextWrite = true;
        viewModel.deleteHabit(3);
        assertEquals(Integer.valueOf(R.string.error_generic), latestMessage);
    }

    @Test
    public void midnightRollover_movesHabitsBetweenSections() {
        today.setValue(TODAY.plusDays(1)); // Tuesday: Gym becomes due
        assertEquals(3, latest.summary.dueToday);
        assertEquals(TODAY.plusDays(1), latest.today);
    }

    @Test
    public void noHabits_reportsAnEmptyList() {
        repository.setHabits();
        assertTrue(latest.items.isEmpty());
        assertFalse(latest.hasAnyHabits);
    }

    @Test
    public void streakShownInTheRow_followsTheCompletions() {
        repository.setCompletions(completion(1, -2, 1), completion(1, -1, 1));
        assertEquals(2, row("Read").currentStreak);
        viewModel.onCheckTapped(row("Read"));
        assertEquals(3, row("Read").currentStreak);
    }
}
