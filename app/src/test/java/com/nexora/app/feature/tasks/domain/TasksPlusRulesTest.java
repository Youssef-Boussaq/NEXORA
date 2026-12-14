package com.nexora.app.feature.tasks.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.nexora.app.feature.tasks.data.TaskEntity;

import org.junit.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Repeating tasks, tags, search and checklist progress: the pure rules. */
public class TasksPlusRulesTest {

    private static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");
    // 2026-03-16 is a Monday.
    private static final LocalDate MON = LocalDate.of(2026, 3, 16);

    private static LocalDate step(RecurrenceType type, int interval, int anchor, LocalDate from) {
        return RecurrenceRules.step(type, interval, anchor, from);
    }

    private static LocalDate after(RecurrenceType type, int interval, int anchor, LocalDate due, LocalDate today) {
        return RecurrenceRules.nextAfterCompletion(type, interval, anchor, due, today);
    }

    private static TaskEntity task(String title, String description, String tags) {
        TaskEntity t = new TaskEntity();
        t.id = 1;
        t.title = title;
        t.description = description;
        t.tags = tags;
        return t;
    }

    // ---- stepping through the pattern ----

    @Test
    public void daily_weekly_everyNDays() {
        assertEquals(LocalDate.of(2026, 3, 17), step(RecurrenceType.DAILY, 1, 0, MON));
        assertEquals(LocalDate.of(2026, 3, 23), step(RecurrenceType.WEEKLY, 1, 0, MON));
        assertEquals(LocalDate.of(2026, 3, 19), step(RecurrenceType.EVERY_N_DAYS, 3, 0, MON));
        assertEquals(LocalDate.of(2026, 3, 18), step(RecurrenceType.EVERY_N_DAYS, 1, 0, MON)); // below 2 counts as 2
    }

    @Test
    public void weekdays_skipTheWeekend() {
        assertEquals(LocalDate.of(2026, 3, 17), step(RecurrenceType.WEEKDAYS, 1, 0, MON));
        assertEquals(LocalDate.of(2026, 3, 23), step(RecurrenceType.WEEKDAYS, 1, 0, LocalDate.of(2026, 3, 20))); // Fri
        assertEquals(LocalDate.of(2026, 3, 23), step(RecurrenceType.WEEKDAYS, 1, 0, LocalDate.of(2026, 3, 21))); // Sat
        assertEquals(LocalDate.of(2026, 3, 23), step(RecurrenceType.WEEKDAYS, 1, 0, LocalDate.of(2026, 3, 22))); // Sun
    }

    @Test
    public void monthly_keepsTheDay_andShortMonthsDoNotMoveItForGood() {
        assertEquals(LocalDate.of(2026, 4, 16), step(RecurrenceType.MONTHLY, 1, 0, MON));
        assertEquals(LocalDate.of(2027, 1, 15), step(RecurrenceType.MONTHLY, 1, 0, LocalDate.of(2026, 12, 15)));
        // the 31st: February is short...
        assertEquals(LocalDate.of(2026, 2, 28), step(RecurrenceType.MONTHLY, 1, 31, LocalDate.of(2026, 1, 31)));
        // ...but with the anchor March gets its 31st back
        assertEquals(LocalDate.of(2026, 3, 31), step(RecurrenceType.MONTHLY, 1, 31, LocalDate.of(2026, 2, 28)));
        // without an anchor it would stay on the 28th
        assertEquals(LocalDate.of(2026, 3, 28), step(RecurrenceType.MONTHLY, 1, 0, LocalDate.of(2026, 2, 28)));
        assertEquals(LocalDate.of(2024, 2, 29), step(RecurrenceType.MONTHLY, 1, 31, LocalDate.of(2024, 1, 31))); // leap year
    }

    @Test
    public void notRepeating_hasNoNextDate() {
        try {
            step(RecurrenceType.NONE, 1, 0, MON);
            fail("NONE does not repeat");
        } catch (IllegalArgumentException expected) {
            // fine
        }
    }

    @Test
    public void everyNDays_acceptsTwoToThreeSixtyFive() {
        assertFalse(RecurrenceRules.isValidInterval(RecurrenceType.EVERY_N_DAYS, 1));
        assertTrue(RecurrenceRules.isValidInterval(RecurrenceType.EVERY_N_DAYS, 2));
        assertTrue(RecurrenceRules.isValidInterval(RecurrenceType.EVERY_N_DAYS, 365));
        assertFalse(RecurrenceRules.isValidInterval(RecurrenceType.EVERY_N_DAYS, 366));
        assertTrue(RecurrenceRules.isValidInterval(RecurrenceType.DAILY, 0)); // the number does not matter
    }

    // ---- the next copy after completion ----

    @Test
    public void completedOnTheDay_theNextDayComes() {
        assertEquals(LocalDate.of(2026, 3, 17), after(RecurrenceType.DAILY, 1, 0, MON, MON));
    }

    @Test
    public void completedLate_noPileOfMissedCopies() {
        LocalDate longAgo = LocalDate.of(2026, 3, 10);
        assertEquals(LocalDate.of(2026, 3, 17), after(RecurrenceType.DAILY, 1, 0, longAgo, MON));
        // weekly Monday task finished on a Wednesday: next Monday
        assertEquals(LocalDate.of(2026, 3, 23), after(RecurrenceType.WEEKLY, 1, 0, LocalDate.of(2026, 3, 2),
                LocalDate.of(2026, 3, 18)));
        // a Friday weekday task finished on Monday: Tuesday
        assertEquals(LocalDate.of(2026, 3, 17), after(RecurrenceType.WEEKDAYS, 1, 0, LocalDate.of(2026, 3, 13), MON));
        // monthly on the 31st finished in March: March 31st
        assertEquals(LocalDate.of(2026, 3, 31), after(RecurrenceType.MONTHLY, 1, 31, LocalDate.of(2026, 1, 31), MON));
    }

    @Test
    public void completedEarly_theNextOneFollowsTheDueDate() {
        assertEquals(LocalDate.of(2026, 3, 21), after(RecurrenceType.DAILY, 1, 0, LocalDate.of(2026, 3, 20), MON));
        assertEquals(LocalDate.of(2026, 3, 30), after(RecurrenceType.WEEKLY, 1, 0, LocalDate.of(2026, 3, 23), MON));
    }

    // ---- spawnNext ----

    @Test
    public void spawnNext_copiesTheTask_andMovesDateAndReminder() {
        TaskEntity done = task("Water plants", "Balcony", "home,weekly");
        done.id = 7;
        done.uuid = "u-7";
        done.categoryId = 2;
        done.priority = TaskPriority.HIGH;
        done.status = TaskStatus.COMPLETED;
        done.completedAt = 123L;
        done.dueDate = (int) MON.toEpochDay();
        done.startTime = 10 * 60;
        done.recurrenceType = RecurrenceType.DAILY;
        done.reminderAt = ReminderPlanner.computeReminderAt(done.dueDate, done.startTime, ReminderOffset.values()[1], ZONE);
        ReminderOffset offset = ReminderPlanner.inferOffset(done.dueDate, done.startTime, done.reminderAt, ZONE);

        TaskEntity next = TaskRules.spawnNext(done, MON, ZONE, 5_000L);
        assertTrue(next != null);
        assertEquals(0, next.id);
        assertEquals("", next.uuid);
        assertEquals(TaskStatus.PENDING, next.status);
        assertNull(next.completedAt);
        assertEquals((int) MON.plusDays(1).toEpochDay(), (int) next.dueDate);
        assertEquals("Water plants", next.title);
        assertEquals("Balcony", next.description);
        assertEquals("home,weekly", next.tags);
        assertEquals(TaskPriority.HIGH, next.priority);
        assertEquals(2, next.categoryId);
        assertEquals(RecurrenceType.DAILY, next.recurrenceType);
        assertEquals("u-7", next.recurrenceSeries);
        assertEquals(5_000L, next.createdAt);
        assertEquals(ReminderPlanner.computeReminderAt(next.dueDate, done.startTime, offset, ZONE), (long) next.reminderAt);
        assertEquals(MON.getDayOfMonth(), next.recurrenceAnchorDay);
    }

    @Test
    public void spawnNext_keepsTheSeriesAndAnchorOfALaterCopy() {
        TaskEntity done = task("Rent", "", "");
        done.uuid = "u-2";
        done.recurrenceSeries = "series-1";
        done.recurrenceType = RecurrenceType.MONTHLY;
        done.recurrenceAnchorDay = 31;
        done.dueDate = (int) LocalDate.of(2026, 2, 28).toEpochDay();
        TaskEntity next = TaskRules.spawnNext(done, LocalDate.of(2026, 2, 28), ZONE, 1L);
        assertEquals("series-1", next.recurrenceSeries);
        assertEquals(31, next.recurrenceAnchorDay);
        assertEquals(LocalDate.of(2026, 3, 31).toEpochDay(), (long) next.dueDate);
        assertNull(next.reminderAt);
    }

    @Test
    public void spawnNext_needsARepeatAndADate() {
        TaskEntity once = task("Once", "", "");
        once.dueDate = (int) MON.toEpochDay();
        assertNull(TaskRules.spawnNext(once, MON, ZONE, 1L));
        TaskEntity noDate = task("No date", "", "");
        noDate.recurrenceType = RecurrenceType.DAILY;
        assertNull(TaskRules.spawnNext(noDate, MON, ZONE, 1L));
    }

    // ---- validation ----

    @Test
    public void validation_aRepeatNeedsADate_andASensibleInterval() {
        long now = 1_000L;
        assertEquals(TaskValidationResult.RecurrenceError.NEEDS_DATE, TaskValidator.validate("t", "", null, false, null, now,
                RecurrenceType.WEEKLY, 1).recurrence);
        assertEquals(TaskValidationResult.RecurrenceError.BAD_INTERVAL, TaskValidator.validate("t", "", 100, false, null, now,
                RecurrenceType.EVERY_N_DAYS, 1).recurrence);
        assertTrue(TaskValidator.validate("t", "", 100, false, null, now, RecurrenceType.EVERY_N_DAYS, 3).isValid());
        assertTrue(TaskValidator.validate("t", "", null, false, null, now, RecurrenceType.NONE, 1).isValid());
        assertTrue(TaskValidator.validate("t", "", null, false, null, now).isValid()); // the older call still works
        assertFalse(new TaskValidationResult(null, null, null, TaskValidationResult.RecurrenceError.NEEDS_DATE).isValid());
    }

    // ---- tags ----

    @Test
    public void tags_areCleanedUp() {
        assertEquals("Work", TaskTags.normalize("#Work "));
        assertEquals("my-tag", TaskTags.normalize("  my tag "));
        assertEquals("a-b", TaskTags.normalize("a,b"));
        assertEquals("", TaskTags.normalize("###"));
        assertEquals("", TaskTags.normalize(null));
    }

    @Test
    public void tags_rules() {
        List<String> tags = new ArrayList<>(Arrays.asList("work", "home"));
        assertNull(TaskTags.problem(tags, "urgent"));
        assertEquals(TaskTags.Problem.EMPTY, TaskTags.problem(tags, ""));
        assertEquals(TaskTags.Problem.DUPLICATE, TaskTags.problem(tags, "WORK"));
        assertEquals(TaskTags.Problem.TOO_LONG, TaskTags.problem(tags, "123456789012345678901"));
        assertNull(TaskTags.problem(tags, "12345678901234567890"));
        tags.addAll(Arrays.asList("a", "b", "c"));
        assertEquals(TaskTags.Problem.TOO_MANY, TaskTags.problem(tags, "d"));
    }

    @Test
    public void tags_storeAsOneText() {
        List<String> tags = Arrays.asList("work", "home");
        assertEquals("work,home", TaskTags.join(tags));
        assertEquals(tags, TaskTags.parse("work,home"));
        assertEquals(Arrays.asList("a", "b"), TaskTags.parse(" a , ,b,A "));
        assertEquals(Collections.emptyList(), TaskTags.parse(""));
        assertEquals(Collections.emptyList(), TaskTags.parse(null));
        assertEquals("", TaskTags.join(Collections.emptyList()));
        assertTrue(TaskTags.hasTagStartingWith("work,home", "wo"));
        assertFalse(TaskTags.hasTagStartingWith("work,home", "ork"));
    }

    // ---- search ----

    @Test
    public void search_everyWordMustMatch_ignoringCaseAndAccents() {
        TaskEntity t = task("Réunion équipe", "Préparer le budget", "work");
        assertTrue(TaskSearch.matches(t, "reunion"));
        assertTrue(TaskSearch.matches(t, "REUNION budget"));
        assertTrue(TaskSearch.matches(t, "equipe"));
        assertFalse(TaskSearch.matches(t, "reunion voyage"));
        assertTrue(TaskSearch.matches(t, "wor")); // tags are searched too
        assertTrue(TaskSearch.matches(t, "   "));
        assertTrue(TaskSearch.matches(t, null));
    }

    @Test
    public void search_aHashLooksOnlyAtTags() {
        TaskEntity tagged = task("Plan", "", "work,Home");
        TaskEntity named = task("Work on the plan", "", "");
        assertTrue(TaskSearch.matches(tagged, "#work"));
        assertTrue(TaskSearch.matches(tagged, "#ho"));
        assertFalse(TaskSearch.matches(named, "#work")); // the word is in the title, not a tag
        assertFalse(TaskSearch.matches(tagged, "#travel"));
        assertTrue(TaskSearch.matches(tagged, "#work plan"));
        assertTrue(TaskSearch.matches(tagged, "#")); // a lone # means nothing yet
    }

    // ---- query and list ----

    @Test
    public void search_ignoresTheTab_andCancelledTasksAreIncluded() {
        TaskEntity nextWeek = task("Buy milk", "", "");
        nextWeek.id = 1;
        nextWeek.dueDate = (int) MON.plusDays(7).toEpochDay();
        TaskEntity cancelled = task("Buy bread", "", "");
        cancelled.id = 2;
        cancelled.status = TaskStatus.CANCELLED;
        TaskEntity unrelated = task("Call mum", "", "");
        unrelated.id = 3;
        unrelated.dueDate = (int) MON.toEpochDay();
        List<TaskEntity> all = Arrays.asList(nextWeek, cancelled, unrelated);

        TaskQuery today = TaskQuery.initial(); // the Today tab shows only the unrelated task
        assertEquals(2, TaskListBuilder.build(all, today, MON).size()); // header + task
        List<TaskListItem> found = TaskListBuilder.build(all, today.withSearch("buy"), MON);
        int tasks = 0;
        for (TaskListItem item : found) if (item.type == TaskListItem.Type.TASK) tasks++;
        assertEquals(2, tasks);
    }

    @Test
    public void search_stillRespectsTheCategoryFilter() {
        TaskEntity a = task("Buy milk", "", "");
        a.id = 1;
        a.categoryId = 1;
        TaskEntity b = task("Buy bread", "", "");
        b.id = 2;
        b.categoryId = 2;
        TaskQuery q = TaskQuery.initial().withSearch("buy").withCategory(2);
        List<TaskListItem> items = TaskListBuilder.build(Arrays.asList(a, b), q, MON);
        assertEquals(2, items.size());
        assertEquals(2L, items.get(1).task.id);
    }

    @Test
    public void query_searchIsPartOfItsIdentity() {
        TaskQuery base = TaskQuery.initial();
        assertEquals(base, base.withSearch(""));
        assertNotEquals(base, base.withSearch("milk"));
        assertEquals(base.withSearch("milk"), base.withSearch("  milk "));
        assertTrue(base.withSearch("milk").isSearching());
        assertFalse(base.isSearching());
        assertFalse(base.withSearch("milk").hasActiveFilters()); // searching is not a filter chip
        assertEquals("milk", base.withSearch("milk").withTab(TaskTab.ALL).withCategory(2).search); // kept when other parts change
        assertEquals("", base.withSearch(null).search);
    }

    // ---- checklist progress ----

    @Test
    public void progress() {
        assertTrue(new SubtaskProgress(0, 0).isEmpty());
        assertFalse(new SubtaskProgress(0, 3).isEmpty());
        assertTrue(new SubtaskProgress(3, 3).isComplete());
        assertFalse(new SubtaskProgress(2, 3).isComplete());
        assertFalse(new SubtaskProgress(0, 0).isComplete());
        assertEquals(new SubtaskProgress(1, 2), new SubtaskProgress(1, 2));
        assertNotEquals(new SubtaskProgress(1, 2), new SubtaskProgress(2, 2));
    }

    @Test
    public void listRows_changeWhenTheirProgressChanges() {
        TaskEntity t = task("T", "", "");
        TaskListItem plain = TaskListItem.task(t);
        TaskListItem half = plain.withProgress(new SubtaskProgress(1, 2));
        assertTrue(plain.sameContent(TaskListItem.task(t)));
        assertFalse(plain.sameContent(half));
        assertFalse(half.sameContent(half.withProgress(new SubtaskProgress(2, 2))));
        assertTrue(half.sameContent(plain.withProgress(new SubtaskProgress(1, 2))));
        assertEquals(plain.key(), half.key());
    }

    @Test
    public void taskContent_includesTheNewFields() {
        TaskEntity a = task("A", "", "x");
        TaskEntity b = a.copy();
        assertTrue(a.sameContent(b));
        b.tags = "y";
        assertFalse(a.sameContent(b));
        b = a.copy();
        b.recurrenceType = RecurrenceType.DAILY;
        assertFalse(a.sameContent(b));
        b = a.copy();
        b.recurrenceInterval = 5;
        assertFalse(a.sameContent(b));
        b = a.copy();
        b.recurrenceSeries = "s";
        assertFalse(a.sameContent(b));
        assertEquals("x", a.copy().tags);
    }
}
