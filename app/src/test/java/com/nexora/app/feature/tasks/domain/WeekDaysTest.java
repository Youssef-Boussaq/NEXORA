package com.nexora.app.feature.tasks.domain;

import static com.nexora.app.feature.tasks.TestTasks.TODAY;
import static com.nexora.app.feature.tasks.TestTasks.TODAY_EPOCH;
import static com.nexora.app.feature.tasks.TestTasks.task;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.nexora.app.feature.tasks.FakeTaskRepository;
import com.nexora.app.feature.tasks.ui.TasksUiState;
import com.nexora.app.feature.tasks.ui.TasksViewModel;

import org.junit.Rule;
import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/** The week strip and choosing a day on the planner. "Today" is Monday 2026-03-16. */
public class WeekDaysTest {

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    @Test
    public void week_runsMondayToSunday_aroundTheSelectedDay() {
        List<WeekDays.Day> days = WeekDays.of(Arrays.asList(), TODAY.plusDays(3), TODAY);
        assertEquals(7, days.size());
        assertEquals(DayOfWeek.MONDAY, days.get(0).date.getDayOfWeek());
        assertEquals(TODAY, days.get(0).date);
        assertTrue(days.get(0).today);
        assertTrue(days.get(3).selected);
        assertFalse(days.get(0).selected);
    }

    @Test
    public void week_countsOnlyOpenTasksPerDay() {
        List<WeekDays.Day> days = WeekDays.of(Arrays.asList(
                task(1, "a", 1), task(2, "b", 1), task(3, "c", 1, TaskStatus.COMPLETED),
                task(4, "d", 2, TaskStatus.CANCELLED), task(5, "e", 9), task(6, "f", null)), TODAY, TODAY);
        assertEquals(0, days.get(0).openTasks);
        assertEquals(2, days.get(1).openTasks);
        assertEquals(0, days.get(2).openTasks);
    }

    @Test
    public void query_remembersTheDay_untilTheTabChanges() {
        TaskQuery query = TaskQuery.initial().withDay(TODAY_EPOCH + 2);
        assertEquals(Integer.valueOf(TODAY_EPOCH + 2), query.withSort(TaskSort.PRIORITY).day);
        assertNull(query.withTab(TaskTab.ALL).day);
        assertNotEquals(TaskQuery.initial(), query);
    }

    @Test
    public void selectingADay_showsThatDaysTasks_andTodayGoesBackToFollowing() {
        FakeTaskRepository repository = new FakeTaskRepository();
        repository.setTasks(task(1, "today", 0), task(2, "wednesday", 2));
        MutableLiveData<LocalDate> today = new MutableLiveData<>(TODAY);
        TasksViewModel viewModel = new TasksViewModel(repository, today);
        viewModel.getState().observeForever(s -> { });

        viewModel.selectDay(TODAY.plusDays(2));
        TasksUiState state = viewModel.getState().getValue();
        assertEquals(2, state.items.size()); // header + the Wednesday task
        assertEquals("wednesday", state.items.get(1).task.title);

        viewModel.selectDay(TODAY);
        assertNull(viewModel.getState().getValue().query.day);
    }

    @Test
    public void shiftingTheWeek_keepsTheWeekday() {
        TasksViewModel viewModel = new TasksViewModel(new FakeTaskRepository(), new MutableLiveData<>(TODAY));
        viewModel.getState().observeForever(s -> { });
        viewModel.shiftWeek(1);
        assertEquals(Integer.valueOf(TODAY_EPOCH + 7), viewModel.getState().getValue().query.day);
        viewModel.shiftWeek(-1);
        assertNull(viewModel.getState().getValue().query.day);
    }
}
