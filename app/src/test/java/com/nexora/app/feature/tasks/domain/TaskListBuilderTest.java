package com.nexora.app.feature.tasks.domain;

import static com.nexora.app.feature.tasks.TestTasks.TODAY;
import static com.nexora.app.feature.tasks.TestTasks.TODAY_EPOCH;
import static com.nexora.app.feature.tasks.TestTasks.task;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.nexora.app.feature.tasks.data.TaskEntity;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class TaskListBuilderTest {

    private static List<String> titles(List<TaskListItem> items) {
        List<String> titles = new ArrayList<>();
        for (TaskListItem item : items) {
            if (item.type == TaskListItem.Type.TASK) titles.add(item.task.title);
        }
        return titles;
    }

    private static List<TaskListItem> build(List<TaskEntity> all, TaskQuery query) {
        return TaskListBuilder.build(all, query, TODAY);
    }

    private final List<TaskEntity> sample = Arrays.asList(
            task(1, "overdue", -2),
            task(2, "today", 0),
            task(3, "today done", 0, TaskStatus.COMPLETED),
            task(4, "tomorrow", 1),
            task(5, "later", 7),
            task(6, "undated", null),
            task(7, "cancelled today", 0, TaskStatus.CANCELLED),
            task(8, "overdue done", -3, TaskStatus.COMPLETED));

    @Test
    public void todayTab_showsTasksDueTodayIncludingCompletedButNotCancelled() {
        List<TaskListItem> items = build(sample, TaskQuery.initial());
        assertEquals(Arrays.asList("today", "today done"), titles(items)); // open first, then completed
    }

    @Test
    public void upcomingTab_showsOnlyOpenFutureTasksSortedByDate() {
        List<TaskListItem> items = build(sample, TaskQuery.initial().withTab(TaskTab.UPCOMING));
        assertEquals(Arrays.asList("tomorrow", "later"), titles(items));
    }

    @Test
    public void overdueTab_showsOnlyOpenPastTasks() {
        List<TaskListItem> items = build(sample, TaskQuery.initial().withTab(TaskTab.OVERDUE));
        assertEquals(Arrays.asList("overdue"), titles(items));
    }

    @Test
    public void allTab_showsEverythingWithUndatedLast() {
        List<TaskListItem> items = build(sample, TaskQuery.initial().withTab(TaskTab.ALL));
        assertEquals(8, titles(items).size());
        List<String> titles = titles(items);
        assertEquals("undated", titles.get(titles.size() - 1));
        assertEquals("overdue done", titles.get(0)); // earliest date first
    }

    @Test
    public void groupsByDate_withOneHeaderPerDay() {
        List<TaskListItem> items = build(sample, TaskQuery.initial().withTab(TaskTab.ALL));
        int headers = 0;
        for (TaskListItem item : items) {
            if (item.type == TaskListItem.Type.DATE_HEADER) headers++;
        }
        // days: -3, -2, 0, +1, +7, and "no date"
        assertEquals(6, headers);
        assertEquals(TaskListItem.Type.DATE_HEADER, items.get(0).type);
        assertEquals(Integer.valueOf(TODAY_EPOCH - 3), items.get(0).day);
        assertNull(items.get(items.size() - 2).day); // the last header is "no date"
    }

    @Test
    public void emptyInput_givesEmptyList() {
        assertTrue(build(new ArrayList<>(), TaskQuery.initial()).isEmpty());
    }

    @Test
    public void categoryFilter_keepsOnlyThatCategory() {
        TaskEntity work = task(10, "work task", 0);
        work.categoryId = 2L;
        List<TaskEntity> all = Arrays.asList(task(11, "personal task", 0), work);
        List<TaskListItem> items = build(all, TaskQuery.initial().withCategory(2L));
        assertEquals(Arrays.asList("work task"), titles(items));
    }

    @Test
    public void statusFilter_keepsOnlyThatStatus() {
        List<TaskListItem> items = build(sample,
                TaskQuery.initial().withTab(TaskTab.ALL).withStatus(TaskStatus.COMPLETED));
        assertEquals(Arrays.asList("overdue done", "today done"), titles(items));
    }

    @Test
    public void statusFilter_cancelled_isVisibleEvenOnTodayTab() {
        List<TaskListItem> items = build(sample, TaskQuery.initial().withStatus(TaskStatus.CANCELLED));
        assertEquals(Arrays.asList("cancelled today"), titles(items));
    }

    @Test
    public void filtersCombine() {
        TaskEntity a = task(20, "a", 0);
        a.categoryId = 2L;
        TaskEntity b = task(21, "b", 0, TaskStatus.COMPLETED);
        b.categoryId = 2L;
        List<TaskListItem> items = build(Arrays.asList(a, b, task(22, "c", 0)),
                TaskQuery.initial().withCategory(2L).withStatus(TaskStatus.PENDING));
        assertEquals(Arrays.asList("a"), titles(items));
    }

    @Test
    public void deadlineSort_ordersByDueDateThenStartTimeThenPriority() {
        TaskEntity late = task(30, "late", 0);
        late.startTime = 18 * 60;
        TaskEntity early = task(31, "early", 0);
        early.startTime = 8 * 60;
        TaskEntity noTime = task(32, "no time", 0);
        TaskEntity urgentNoTime = task(33, "urgent no time", 0, TaskPriority.URGENT);
        List<TaskListItem> items = build(Arrays.asList(late, noTime, urgentNoTime, early), TaskQuery.initial());
        assertEquals(Arrays.asList("early", "late", "urgent no time", "no time"), titles(items));
    }

    @Test
    public void prioritySort_ordersByUrgencyAndGroupsByPriority() {
        List<TaskEntity> all = Arrays.asList(
                task(40, "low", 0, TaskPriority.LOW),
                task(41, "urgent", 0, TaskPriority.URGENT),
                task(42, "high a", 0, TaskPriority.HIGH),
                task(43, "high b", 1, TaskPriority.HIGH));
        List<TaskListItem> items = build(all, TaskQuery.initial().withTab(TaskTab.ALL).withSort(TaskSort.PRIORITY));
        assertEquals(Arrays.asList("urgent", "high a", "high b", "low"), titles(items));
        assertEquals(TaskListItem.Type.PRIORITY_HEADER, items.get(0).type);
        assertEquals(TaskPriority.URGENT, items.get(0).priority);
    }

    @Test
    public void nextTasks_returnsEarliestOpenTasksFromTodayOnward() {
        List<TaskEntity> next = TaskListBuilder.nextTasks(sample, TODAY, 2);
        assertEquals(2, next.size());
        assertEquals("today", next.get(0).title);
        assertEquals("tomorrow", next.get(1).title);
    }

    @Test
    public void nextTasks_excludesOverdueCompletedAndUndated() {
        List<TaskEntity> next = TaskListBuilder.nextTasks(sample, TODAY, 10);
        for (TaskEntity t : next) {
            assertTrue(t.status.isOpen());
            assertTrue(t.dueDate >= TODAY_EPOCH);
        }
        assertEquals(3, next.size()); // today, tomorrow, later
    }

    @Test
    public void listItems_haveStableKeysAndDetectChanges() {
        TaskEntity a = task(50, "a", 0);
        TaskListItem item = TaskListItem.task(a);
        assertEquals("t:50", item.key());
        TaskEntity changed = a.copy();
        changed.title = "b";
        assertTrue(item.sameContent(TaskListItem.task(a.copy())));
        assertEquals(false, item.sameContent(TaskListItem.task(changed)));
        assertEquals("d:null", TaskListItem.dateHeader(null).key());
        assertEquals("p:HIGH", TaskListItem.priorityHeader(TaskPriority.HIGH).key());
    }
}
