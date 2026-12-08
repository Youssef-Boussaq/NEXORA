package com.nexora.app.feature.dashboard;

import static com.nexora.app.feature.tasks.TestTasks.TODAY;
import static com.nexora.app.feature.tasks.TestTasks.task;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.nexora.app.feature.dashboard.domain.ProductivityCalculator;
import com.nexora.app.feature.dashboard.ui.DashboardViewModel;
import com.nexora.app.feature.finance.FakeFinanceRepository;
import com.nexora.app.feature.finance.TestFinance;
import com.nexora.app.feature.habits.FakeHabitRepository;
import com.nexora.app.feature.habits.TestHabits;
import com.nexora.app.feature.settings.FakeProfileRepository;
import com.nexora.app.feature.tasks.FakeTaskRepository;
import com.nexora.app.feature.tasks.domain.TaskStatus;

import org.junit.Rule;
import org.junit.Test;

import java.time.LocalDate;

public class ProductivityAndDashboardTest {

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    @Test
    public void score_isHalfTasksHalfHabits() {
        assertEquals(Integer.valueOf(50), ProductivityCalculator.score(2, 2, 0, 3));
        assertEquals(Integer.valueOf(100), ProductivityCalculator.score(2, 2, 3, 3));
        assertEquals(Integer.valueOf(0), ProductivityCalculator.score(0, 2, 0, 3));
        assertEquals(Integer.valueOf(42), ProductivityCalculator.score(1, 2, 1, 3)); // 25 + 16.67
    }

    @Test
    public void score_usesTheOnlyPartThatHasSomethingPlanned() {
        assertEquals(Integer.valueOf(75), ProductivityCalculator.score(3, 4, 0, 0));
        assertEquals(Integer.valueOf(67), ProductivityCalculator.score(0, 0, 2, 3));
    }

    @Test
    public void score_isNullWhenNothingIsPlanned() {
        assertNull(ProductivityCalculator.score(0, 0, 0, 0));
    }

    @Test
    public void score_roundsHalfUp() {
        assertEquals(Integer.valueOf(13), ProductivityCalculator.score(1, 8, 0, 0)); // 12.5
    }

    @Test
    public void dashboard_combinesEveryModule_andTheName() {
        FakeTaskRepository tasks = new FakeTaskRepository();
        FakeHabitRepository habits = new FakeHabitRepository();
        FakeFinanceRepository finance = new FakeFinanceRepository();
        FakeProfileRepository profiles = new FakeProfileRepository();
        tasks.setTasks(task(1, "Done", 0, TaskStatus.COMPLETED), task(2, "Open", 0));
        habits.setHabits(TestHabits.daily(1, "Read", -3));
        habits.setCompletions(TestHabits.completion(1, 0, 1));
        finance.setTransactions(TestFinance.income(1, 10_000, TestFinance.SALARY, 0));
        finance.openingBalance.setValue(500L);
        MutableLiveData<LocalDate> today = new MutableLiveData<>(TODAY);

        DashboardViewModel viewModel = new DashboardViewModel(tasks, habits, finance, profiles, today);
        viewModel.getState().observeForever(s -> { });

        DashboardViewModel.State state = viewModel.getState().getValue();
        assertEquals("", state.name); // no profile yet
        assertEquals(Integer.valueOf(75), state.productivity); // 50% of tasks + 100% of habits
        assertEquals(10_500, state.balanceMinor);

        profiles.setProfile("Sara", "SYSTEM");
        assertEquals("Sara", viewModel.getState().getValue().name);
    }
}
