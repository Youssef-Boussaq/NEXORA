package com.nexora.app.feature.tasks.domain;

import static com.nexora.app.feature.tasks.TestTasks.TODAY;
import static com.nexora.app.feature.tasks.TestTasks.task;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.nexora.app.feature.tasks.data.TaskEntity;

import org.junit.Test;

public class TaskRulesTest {

    @Test
    public void isOverdue_openTaskBeforeToday_isTrue() {
        assertTrue(TaskRules.isOverdue(task(1, "t", -1), TODAY));
        assertTrue(TaskRules.isOverdue(task(1, "t", -30, TaskStatus.IN_PROGRESS), TODAY));
    }

    @Test
    public void isOverdue_dueToday_isFalse() {
        assertFalse(TaskRules.isOverdue(task(1, "t", 0), TODAY));
    }

    @Test
    public void isOverdue_futureOrUndated_isFalse() {
        assertFalse(TaskRules.isOverdue(task(1, "t", 1), TODAY));
        assertFalse(TaskRules.isOverdue(task(1, "t", null), TODAY));
    }

    @Test
    public void isOverdue_completedOrCancelled_isNeverOverdue() {
        assertFalse(TaskRules.isOverdue(task(1, "t", -5, TaskStatus.COMPLETED), TODAY));
        assertFalse(TaskRules.isOverdue(task(1, "t", -5, TaskStatus.CANCELLED), TODAY));
    }

    @Test
    public void isOverdue_becomesTrueWhenTheDayRollsOver() {
        TaskEntity dueToday = task(1, "t", 0);
        assertFalse(TaskRules.isOverdue(dueToday, TODAY));
        assertTrue(TaskRules.isOverdue(dueToday, TODAY.plusDays(1)));
    }

    @Test
    public void isUpcoming_onlyOpenTasksAfterToday() {
        assertTrue(TaskRules.isUpcoming(task(1, "t", 1), TODAY));
        assertFalse(TaskRules.isUpcoming(task(1, "t", 0), TODAY));
        assertFalse(TaskRules.isUpcoming(task(1, "t", 3, TaskStatus.COMPLETED), TODAY));
        assertFalse(TaskRules.isUpcoming(task(1, "t", null), TODAY));
    }

    @Test
    public void completionRate_handlesZeroAndRounds() {
        assertEquals(0, TaskRules.completionRate(0, 0));
        assertEquals(0, TaskRules.completionRate(3, 0)); // never divides by zero
        assertEquals(50, TaskRules.completionRate(1, 2));
        assertEquals(33, TaskRules.completionRate(1, 3));
        assertEquals(67, TaskRules.completionRate(2, 3));
        assertEquals(100, TaskRules.completionRate(4, 4));
    }

    @Test
    public void withStatus_completing_setsCompletedAt() {
        TaskEntity done = TaskRules.withStatus(task(1, "t", 0), TaskStatus.COMPLETED, 5_000L);
        assertEquals(TaskStatus.COMPLETED, done.status);
        assertEquals(Long.valueOf(5_000L), done.completedAt);
    }

    @Test
    public void withStatus_reopening_clearsCompletedAt() {
        TaskEntity done = TaskRules.withStatus(task(1, "t", 0), TaskStatus.COMPLETED, 5_000L);
        TaskEntity reopened = TaskRules.withStatus(done, TaskStatus.PENDING, 9_000L);
        assertEquals(TaskStatus.PENDING, reopened.status);
        assertNull(reopened.completedAt);
    }

    @Test
    public void withStatus_alreadyCompleted_keepsOriginalCompletionTime() {
        TaskEntity done = TaskRules.withStatus(task(1, "t", 0), TaskStatus.COMPLETED, 5_000L);
        TaskEntity again = TaskRules.withStatus(done, TaskStatus.COMPLETED, 9_000L);
        assertEquals(Long.valueOf(5_000L), again.completedAt);
    }

    @Test
    public void withStatus_cancelling_clearsCompletedAt() {
        TaskEntity done = TaskRules.withStatus(task(1, "t", 0), TaskStatus.COMPLETED, 5_000L);
        assertNull(TaskRules.withStatus(done, TaskStatus.CANCELLED, 9_000L).completedAt);
    }

    @Test
    public void withStatus_doesNotMutateTheOriginal() {
        TaskEntity original = task(1, "t", 0);
        TaskRules.withStatus(original, TaskStatus.COMPLETED, 5_000L);
        assertEquals(TaskStatus.PENDING, original.status);
        assertNull(original.completedAt);
    }
}
