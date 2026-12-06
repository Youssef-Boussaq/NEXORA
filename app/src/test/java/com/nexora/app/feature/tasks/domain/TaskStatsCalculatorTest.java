package com.nexora.app.feature.tasks.domain;

import static com.nexora.app.feature.tasks.TestTasks.TODAY;
import static com.nexora.app.feature.tasks.TestTasks.task;
import static org.junit.Assert.assertEquals;

import com.nexora.app.feature.tasks.data.TaskEntity;

import org.junit.Test;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class TaskStatsCalculatorTest {

    private static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");

    private final List<TaskEntity> tasks = Arrays.asList(
            task(1, "overdue", -2),
            task(2, "today open", 0),
            task(3, "today in progress", 0, TaskStatus.IN_PROGRESS),
            task(4, "today done", 0, TaskStatus.COMPLETED),
            task(5, "future", 3),
            task(6, "cancelled", 0, TaskStatus.CANCELLED),
            task(7, "old done", -5, TaskStatus.COMPLETED));

    @Test
    public void overall_countsEverythingExceptCancelled() {
        TaskStatsCalculator.Summary s = TaskStatsCalculator.overall(tasks, TODAY);
        assertEquals(6, s.total);
        assertEquals(2, s.completed);
        assertEquals(4, s.pending); // overdue, today open, in progress, future
        assertEquals(1, s.overdue);
        assertEquals(33, s.completionRate());
    }

    @Test
    public void overall_withNoTasks_hasZeroRateNotAnError() {
        TaskStatsCalculator.Summary s = TaskStatsCalculator.overall(new ArrayList<>(), TODAY);
        assertEquals(0, s.total);
        assertEquals(0, s.completionRate());
    }

    @Test
    public void forToday_countsOnlyTasksDueToday_butAllOverdue() {
        TaskStatsCalculator.Summary s = TaskStatsCalculator.forToday(tasks, TODAY);
        assertEquals(3, s.total);      // today open, in progress, done (cancelled excluded)
        assertEquals(1, s.completed);
        assertEquals(2, s.pending);
        assertEquals(1, s.overdue);    // the overdue task from two days ago
        assertEquals(33, s.completionRate());
    }

    @Test
    public void weekly_returnsSevenDaysOldestFirstEndingToday() {
        List<TaskStatsCalculator.DayStat> week = TaskStatsCalculator.weekly(tasks, TODAY, ZONE);
        assertEquals(7, week.size());
        assertEquals(TODAY.minusDays(6), week.get(0).date);
        assertEquals(TODAY, week.get(6).date);
    }

    @Test
    public void weekly_countsDueByDueDateAndCompletedByCompletionDay() {
        TaskEntity done = task(10, "done yesterday", 0, TaskStatus.COMPLETED);
        done.completedAt = TODAY.minusDays(1).atTime(15, 0).atZone(ZONE).toInstant().toEpochMilli();
        TaskEntity dueYesterday = task(11, "due yesterday", -1);
        List<TaskStatsCalculator.DayStat> week = TaskStatsCalculator.weekly(
                Arrays.asList(done, dueYesterday), TODAY, ZONE);

        TaskStatsCalculator.DayStat yesterday = week.get(5);
        assertEquals(TODAY.minusDays(1), yesterday.date);
        assertEquals(1, yesterday.due);
        assertEquals(1, yesterday.completed);
        assertEquals(1, week.get(6).due);       // "done" was due today
        assertEquals(0, week.get(6).completed);
    }

    @Test
    public void weekly_usesLocalDayForCompletionTime() {
        // 23:30 local on the 15th is still the 15th even though it is already the 16th in UTC+... zones ahead.
        TaskEntity done = task(12, "late night", null, TaskStatus.COMPLETED);
        done.completedAt = TODAY.minusDays(1).atTime(23, 30).atZone(ZONE).toInstant().toEpochMilli();
        List<TaskStatsCalculator.DayStat> week = TaskStatsCalculator.weekly(
                Arrays.asList(done), TODAY, ZONE);
        assertEquals(1, week.get(5).completed);
        assertEquals(0, week.get(6).completed);
    }

    @Test
    public void weekly_ignoresCancelledAndOutOfRange() {
        TaskEntity cancelled = task(13, "cancelled", 0, TaskStatus.CANCELLED);
        TaskEntity tooOld = task(14, "too old", -10, TaskStatus.COMPLETED);
        tooOld.completedAt = TODAY.minusDays(10).atTime(9, 0).atZone(ZONE).toInstant().toEpochMilli();
        for (TaskStatsCalculator.DayStat day : TaskStatsCalculator.weekly(
                Arrays.asList(cancelled, tooOld), TODAY, ZONE)) {
            assertEquals(0, day.due);
            assertEquals(0, day.completed);
        }
    }
}
