package com.nexora.app.feature.tasks.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.os.SystemClock;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.matcher.ViewMatchers;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.nexora.app.MainActivity;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.TestLock;
import com.nexora.app.TestProfile;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.tasks.data.SubtaskEntity;
import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.domain.RecurrenceType;
import com.nexora.app.feature.tasks.domain.TaskStatus;

import org.hamcrest.Matcher;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.UUID;

/** Repeating tasks, checklists, tags and search on the real screens. */
@RunWith(AndroidJUnit4.class)
public class TasksPlusFlowTest {

    private AppContainer container;

    @Before
    public void emptyTheTaskTable() {
        container = NexoraApp.container(ApplicationProvider.getApplicationContext());
        TestProfile.markOnboarded(container);
        TestLock.reset(container);
        container.database().getOpenHelper().getWritableDatabase().execSQL("DELETE FROM task");
    }

    private TaskEntity insertTask(String title, int dayOffset, String tags) {
        TaskEntity task = new TaskEntity();
        task.uuid = UUID.randomUUID().toString();
        task.title = title;
        task.tags = tags;
        task.categoryId = container.database().taskCategoryDao().getAll().get(0).id;
        task.dueDate = (int) container.clock().today().plusDays(dayOffset).toEpochDay();
        task.createdAt = container.clock().nowMillis();
        task.updatedAt = task.createdAt;
        task.id = container.database().taskDao().insert(task);
        return task;
    }

    private static void waitFor(Matcher<View> matcher) throws InterruptedException {
        long deadline = SystemClock.uptimeMillis() + 15_000;
        while (true) {
            try {
                onView(matcher).check(matches(isDisplayed()));
                return;
            } catch (RuntimeException | AssertionError notYet) {
                if (SystemClock.uptimeMillis() > deadline) throw notYet;
                Thread.sleep(100);
            }
        }
    }

    /** For parts of a long editor that may be below the fold: only the visibility counts, not what is on screen. */
    private static void waitForVisible(Matcher<View> matcher) throws InterruptedException {
        long deadline = SystemClock.uptimeMillis() + 15_000;
        while (true) {
            try {
                onView(matcher).check(matches(withEffectiveVisibility(ViewMatchers.Visibility.VISIBLE)));
                return;
            } catch (RuntimeException | AssertionError notYet) {
                if (SystemClock.uptimeMillis() > deadline) throw notYet;
                Thread.sleep(100);
            }
        }
    }

    private static void waitUntilGone(Matcher<View> matcher) throws InterruptedException {
        long deadline = SystemClock.uptimeMillis() + 15_000;
        while (true) {
            try {
                onView(matcher).check(doesNotExist());
                return;
            } catch (RuntimeException | AssertionError notYet) {
                if (SystemClock.uptimeMillis() > deadline) throw notYet;
                Thread.sleep(100);
            }
        }
    }

    private static void openTasksTab() throws InterruptedException {
        onView(withId(R.id.tasksFragment)).perform(click());
        waitFor(withId(R.id.fab_add_task));
    }

    private int count(String sql) {
        try (android.database.Cursor c = container.database().getOpenHelper().getReadableDatabase().query(sql)) {
            c.moveToFirst();
            return c.getInt(0);
        }
    }

    @Test
    public void aRepeatingTaskWithAChecklistAndATag_isSaved_andCompletingItCreatesTheNext() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openTasksTab();
            onView(withId(R.id.fab_add_task)).perform(click());
            onView(withId(R.id.input_title)).perform(replaceText("Water plants"), closeSoftKeyboard());

            onView(allOf(withText(R.string.repeat_daily), isDescendantOfA(withId(R.id.group_recurrence))))
                    .perform(scrollTo(), click());

            onView(withId(R.id.input_checklist_add)).perform(scrollTo(), replaceText("Balcony"), closeSoftKeyboard());
            onView(withId(R.id.button_checklist_add)).perform(scrollTo(), click());
            onView(withId(R.id.input_checklist_add)).perform(scrollTo(), replaceText("Kitchen"), closeSoftKeyboard());
            onView(withId(R.id.button_checklist_add)).perform(scrollTo(), click());
            waitForVisible(withText("Balcony"));
            waitForVisible(withText("Kitchen"));

            onView(withId(R.id.input_tag_add)).perform(scrollTo(), replaceText("#Home"), closeSoftKeyboard());
            onView(withId(R.id.button_tag_add)).perform(scrollTo(), click());
            waitForVisible(withText("#Home"));

            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitFor(withText("0/2")); // the list row shows the checklist progress

            TaskEntity saved = container.database().taskDao().getOpenDueUpTo(Integer.MAX_VALUE).get(0);
            assertEquals(RecurrenceType.DAILY, saved.recurrenceType);
            assertEquals("Home", saved.tags);
            assertEquals(saved.uuid, saved.recurrenceSeries);
            assertEquals(2, container.database().subtaskDao().getForTask(saved.id).size());

            // Completing it creates tomorrow's copy with a fresh checklist.
            onView(withId(R.id.task_check)).perform(click());
            long deadline = SystemClock.uptimeMillis() + 15_000;
            while (count("SELECT COUNT(*) FROM task") < 2 && SystemClock.uptimeMillis() < deadline) Thread.sleep(100);
            assertEquals(2, count("SELECT COUNT(*) FROM task"));
            List<TaskEntity> open = container.database().taskDao().getOpenDueUpTo(Integer.MAX_VALUE);
            assertEquals(1, open.size());
            TaskEntity next = open.get(0);
            assertEquals(container.clock().today().plusDays(1).toEpochDay(), (long) next.dueDate);
            assertEquals("Home", next.tags);
            List<SubtaskEntity> items = container.database().subtaskDao().getForTask(next.id);
            assertEquals(2, items.size());
            assertTrue(items.stream().noneMatch(i -> i.isDone));

            // Unticking the first one removes the copy it made.
            waitFor(allOf(withId(R.id.task_check), isChecked()));
            onView(withId(R.id.task_check)).perform(click());
            deadline = SystemClock.uptimeMillis() + 15_000;
            while (count("SELECT COUNT(*) FROM task") > 1 && SystemClock.uptimeMillis() < deadline) Thread.sleep(100);
            assertEquals(1, count("SELECT COUNT(*) FROM task"));
        }
    }

    @Test
    public void aRepeatWithoutADate_isRefusedWithAMessage() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openTasksTab();
            onView(withId(R.id.fab_add_task)).perform(click());
            onView(withId(R.id.input_title)).perform(replaceText("No date"), closeSoftKeyboard());
            onView(allOf(withText(R.string.due_none), isDescendantOfA(withId(R.id.group_due))))
                    .perform(scrollTo(), click());
            onView(allOf(withText(R.string.repeat_weekly), isDescendantOfA(withId(R.id.group_recurrence))))
                    .perform(scrollTo(), click());
            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitForVisible(withText(R.string.error_repeat_needs_date));
            assertEquals(0, count("SELECT COUNT(*) FROM task"));
        }
    }

    @Test
    public void everyNDays_needsANumberBetweenTwoAnd365() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openTasksTab();
            onView(withId(R.id.fab_add_task)).perform(click());
            onView(withId(R.id.input_title)).perform(replaceText("Every few"), closeSoftKeyboard());
            onView(allOf(withText(R.string.repeat_every_n), isDescendantOfA(withId(R.id.group_recurrence))))
                    .perform(scrollTo(), click());
            waitForVisible(withId(R.id.input_interval));
            onView(withId(R.id.input_interval)).perform(scrollTo(), replaceText("1"), closeSoftKeyboard());
            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitForVisible(withText(R.string.error_repeat_interval));

            onView(withId(R.id.input_interval)).perform(scrollTo(), replaceText("3"), closeSoftKeyboard());
            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitFor(withText("Every few"));
            assertEquals(1, count("SELECT COUNT(*) FROM task WHERE recurrenceType = 'EVERY_N_DAYS' AND recurrenceInterval = 3"));
        }
    }

    @Test
    public void anExistingChecklist_showsInTheEditor() throws Exception {
        TaskEntity task = insertTask("Trip", 0, "");
        for (String title : new String[]{"Passport", "Tickets"}) {
            SubtaskEntity item = new SubtaskEntity();
            item.taskId = task.id;
            item.title = title;
            item.sortOrder = title.equals("Passport") ? 0 : 1;
            container.database().subtaskDao().insert(item);
        }
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openTasksTab();
            waitFor(withText("0/2"));
            onView(withId(R.id.task_row)).perform(click());
            waitForVisible(withText("Passport"));
            onView(withText("Tickets")).perform(scrollTo()).check(matches(isDisplayed()));
        }
    }

    @Test
    public void search_looksAtEveryTask_byWordsAndByTag() throws Exception {
        insertTask("Buy milk", 7, "");          // next week: not on the Today tab
        insertTask("Call the bank", 0, "");
        insertTask("Gym plan", 3, "health");
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openTasksTab();
            waitFor(withText("Call the bank"));
            onView(withText("Buy milk")).check(doesNotExist());

            onView(withId(R.id.action_search)).perform(click());
            waitFor(withId(R.id.input_search));
            onView(withId(R.id.input_search)).perform(replaceText("MILK"), closeSoftKeyboard());
            waitFor(withText("Buy milk"));
            waitUntilGone(withText("Call the bank"));

            onView(withId(R.id.input_search)).perform(replaceText("#heal"), closeSoftKeyboard());
            waitFor(withText("Gym plan"));
            waitUntilGone(withText("Buy milk"));

            onView(withId(R.id.input_search)).perform(replaceText("nothing like this"), closeSoftKeyboard());
            waitFor(withText(R.string.tasks_search_empty_title));

            // closing the search brings the normal planner back
            onView(withId(R.id.input_search)).perform(replaceText(""), closeSoftKeyboard());
            waitFor(withText("Call the bank"));
            onView(withId(R.id.tabs)).check(matches(withEffectiveVisibility(ViewMatchers.Visibility.VISIBLE)));
        }
    }

    @Test
    public void aTaskRow_showsItsTagsAndRepeat() throws Exception {
        TaskEntity task = insertTask("Report", 0, "work,urgent");
        task.recurrenceType = RecurrenceType.WEEKLY;
        task.recurrenceSeries = task.uuid;
        container.database().taskDao().update(task);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openTasksTab();
            waitFor(allOf(withId(R.id.task_meta), withText(containsString("#work #urgent"))));
            onView(allOf(withId(R.id.task_meta), withText(containsString("Every week")))).check(matches(isDisplayed()));
        }
        assertEquals(TaskStatus.PENDING, container.database().taskDao().getById(task.id).status);
    }
}
