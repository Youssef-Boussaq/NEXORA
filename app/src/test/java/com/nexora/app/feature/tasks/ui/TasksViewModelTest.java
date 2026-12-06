package com.nexora.app.feature.tasks.ui;

import static com.nexora.app.feature.tasks.TestTasks.TODAY;
import static com.nexora.app.feature.tasks.TestTasks.task;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.feature.tasks.FakeTaskRepository;
import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.domain.TaskListItem;
import com.nexora.app.feature.tasks.domain.TaskQuery;
import com.nexora.app.feature.tasks.domain.TaskSort;
import com.nexora.app.feature.tasks.domain.TaskStatus;
import com.nexora.app.feature.tasks.domain.TaskTab;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class TasksViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    private FakeTaskRepository repository;
    private MutableLiveData<LocalDate> today;
    private TasksViewModel viewModel;
    private TasksUiState latest;
    private Integer latestMessage;

    @Before
    public void setUp() {
        repository = new FakeTaskRepository();
        today = new MutableLiveData<>(TODAY);
        repository.setTasks(
                task(1, "overdue", -1),
                task(2, "today", 0),
                task(3, "tomorrow", 1));
        viewModel = new TasksViewModel(repository, today);
        viewModel.getState().observeForever((Observer<TasksUiState>) state -> latest = state);
        viewModel.getMessages().observeForever((Observer<Event<Integer>>) e -> latestMessage = e.getContentIfNotHandled());
    }

    private List<String> titles() {
        List<String> titles = new ArrayList<>();
        for (TaskListItem item : latest.items) {
            if (item.type == TaskListItem.Type.TASK) titles.add(item.task.title);
        }
        return titles;
    }

    @Test
    public void initialState_isTodayTab() {
        assertNotNull(latest);
        assertEquals(TaskTab.TODAY, latest.query.tab);
        assertEquals(List.of("today"), titles());
        assertTrue(latest.hasAnyTasks);
    }

    @Test
    public void setTab_changesTheVisibleTasks() {
        viewModel.setTab(TaskTab.OVERDUE);
        assertEquals(List.of("overdue"), titles());
        viewModel.setTab(TaskTab.UPCOMING);
        assertEquals(List.of("tomorrow"), titles());
        viewModel.setTab(TaskTab.ALL);
        assertEquals(3, titles().size());
    }

    @Test
    public void categoryFilter_andClearFilters() {
        TaskEntity work = task(4, "work today", 0);
        work.categoryId = 2L;
        repository.setTasks(task(2, "today", 0), work);

        viewModel.setCategory(2L);
        assertEquals(List.of("work today"), titles());
        assertTrue(latest.query.hasActiveFilters());

        viewModel.clearFilters();
        assertEquals(2, titles().size());
        assertTrue(!latest.query.hasActiveFilters());
    }

    @Test
    public void statusFilter_andSort() {
        viewModel.setTab(TaskTab.ALL);
        viewModel.setStatus(TaskStatus.COMPLETED);
        assertTrue(titles().isEmpty());
        viewModel.setStatus(null);
        viewModel.setSort(TaskSort.PRIORITY);
        assertEquals(TaskSort.PRIORITY, latest.query.sort);
        assertEquals(TaskListItem.Type.PRIORITY_HEADER, latest.items.get(0).type);
    }

    @Test
    public void midnightRollover_movesTasksBetweenTabs() {
        today.setValue(TODAY.plusDays(1));
        assertEquals(List.of("tomorrow"), titles()); // "tomorrow" is now today
        viewModel.setTab(TaskTab.OVERDUE);
        assertEquals(List.of("overdue", "today").size(), titles().size());
    }

    @Test
    public void emptyRepository_reportsNoTasksAtAll() {
        repository.setTasks();
        assertTrue(latest.items.isEmpty());
        assertEquals(false, latest.hasAnyTasks);
    }

    @Test
    public void toggleCompleted_completesThenReopens() {
        viewModel.toggleCompleted(repository.tasks.getValue().get(1)); // "today"
        TaskEntity afterComplete = repository.tasks.getValue().get(1);
        assertEquals(TaskStatus.COMPLETED, afterComplete.status);
        assertEquals(Long.valueOf(repository.nowMillis), afterComplete.completedAt);

        viewModel.toggleCompleted(afterComplete);
        TaskEntity afterReopen = repository.tasks.getValue().get(1);
        assertEquals(TaskStatus.PENDING, afterReopen.status);
        assertNull(afterReopen.completedAt);
    }

    @Test
    public void toggleCompleted_failure_showsAMessage() {
        repository.failNextWrite = true;
        viewModel.toggleCompleted(repository.tasks.getValue().get(0));
        assertEquals(Integer.valueOf(R.string.error_generic), latestMessage);
    }

    @Test
    public void deleteTask_success_confirmsWithAMessage() {
        viewModel.deleteTask(2L);
        assertEquals(List.of(2L), repository.deleted);
        assertEquals(Integer.valueOf(R.string.task_deleted), latestMessage);
    }

    @Test
    public void deleteTask_failure_showsAnError() {
        repository.failNextWrite = true;
        viewModel.deleteTask(2L);
        assertEquals(Integer.valueOf(R.string.error_generic), latestMessage);
    }

    @Test
    public void settingTheSameTabAgain_doesNotRebuildTheQuery() {
        TaskQuery before = latest.query;
        viewModel.setTab(TaskTab.TODAY);
        assertEquals(before, latest.query);
    }
}
