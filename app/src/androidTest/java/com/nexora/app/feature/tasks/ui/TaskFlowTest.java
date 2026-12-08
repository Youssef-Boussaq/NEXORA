package com.nexora.app.feature.tasks.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;

import android.os.SystemClock;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.nexora.app.MainActivity;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.TestProfile;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.tasks.data.TaskEntity;

import org.hamcrest.Matcher;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.UUID;

/**
 * Drives the real screens against the real database. Turn device animations off before running
 * (see CLAUDE.md). Repository writes finish on a background thread, so assertions poll briefly.
 */
@RunWith(AndroidJUnit4.class)
public class TaskFlowTest {

    private AppContainer container;

    @Before
    public void emptyTheTaskTable() {
        container = NexoraApp.container(ApplicationProvider.getApplicationContext());
        TestProfile.markOnboarded(container);
        container.database().getOpenHelper().getWritableDatabase().execSQL("DELETE FROM task");
    }

    /** Inserts a task straight into the database, relative to today. */
    private void insertTask(String title, int dayOffset) {
        TaskEntity task = new TaskEntity();
        task.uuid = UUID.randomUUID().toString();
        task.title = title;
        task.categoryId = container.database().taskCategoryDao().getAll().get(0).id;
        task.dueDate = (int) container.clock().today().plusDays(dayOffset).toEpochDay();
        task.createdAt = container.clock().nowMillis();
        task.updatedAt = task.createdAt;
        container.database().taskDao().insert(task);
    }

    private static void waitFor(Matcher<View> matcher) throws InterruptedException {
        long deadline = SystemClock.uptimeMillis() + 5_000;
        while (true) {
            try {
                onView(matcher).check(matches(isDisplayed()));
                return;
            } catch (RuntimeException | AssertionError notYet) {
                if (SystemClock.uptimeMillis() > deadline) {
                    throw notYet;
                }
                Thread.sleep(100);
            }
        }
    }

    private static void openTasksTab() throws InterruptedException {
        onView(withId(R.id.tasksFragment)).perform(click());
        waitFor(withId(R.id.fab_add_task));
    }

    @Test
    public void emptyPlanner_invitesYouToAddTheFirstTask() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openTasksTab();
            waitFor(withText(R.string.tasks_empty_first_title));
        }
    }

    @Test
    public void addTask_thenCompleteItAndDeleteItWithConfirmation() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openTasksTab();

            // Add
            onView(withId(R.id.fab_add_task)).perform(click());
            // replaceText skips the soft keyboard, whose auto-capitalise can double the first letter on emulators.
            onView(withId(R.id.input_title)).perform(replaceText("Buy milk"), closeSoftKeyboard());
            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitFor(withText("Buy milk"));

            // Complete, then reopen
            onView(withId(R.id.task_check)).perform(click());
            waitFor(allOf(withId(R.id.task_check), isChecked()));
            onView(withId(R.id.task_check)).perform(click());
            waitFor(allOf(withId(R.id.task_check), not(isChecked())));

            // Delete: the confirmation dialog must appear, and cancelling keeps the task
            onView(withId(R.id.task_more)).perform(click());
            onView(withText(R.string.action_delete)).perform(click());
            onView(withText(R.string.task_delete_title)).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withText(R.string.action_cancel)).inRoot(isDialog()).perform(click());
            onView(withText("Buy milk")).check(matches(isDisplayed()));

            // Delete for real
            onView(withId(R.id.task_more)).perform(click());
            onView(withText(R.string.action_delete)).perform(click());
            onView(withText(R.string.action_delete)).inRoot(isDialog()).perform(click());
            waitFor(withText(R.string.tasks_empty_first_title));
            onView(withId(R.id.task_list)).check(matches(not(isDisplayed())));
            assertEquals("the task must be gone from the database", 0, countTasks());
        }
    }

    private int countTasks() {
        try (android.database.Cursor cursor = container.database().getOpenHelper().getReadableDatabase()
                .query("SELECT COUNT(*) FROM task")) {
            cursor.moveToFirst();
            return cursor.getInt(0);
        }
    }

    @Test
    public void saveWithoutTitle_showsAnInlineErrorAndStaysOnTheEditor() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openTasksTab();
            onView(withId(R.id.fab_add_task)).perform(click());
            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitFor(withText(R.string.error_title_required));
            onView(withId(R.id.input_title)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void overdueTask_appearsOnTheOverdueTabWithABadge() throws Exception {
        insertTask("Pay the bill", -2);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openTasksTab();
            onView(withId(R.id.tab_overdue)).perform(click());
            waitFor(withText("Pay the bill"));
            onView(withId(R.id.task_overdue)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void tasksDueTomorrow_showOnUpcomingNotToday() throws Exception {
        insertTask("Plan the trip", 1);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openTasksTab();
            waitFor(withText(R.string.tasks_empty_today_title)); // nothing due today
            onView(withId(R.id.tab_upcoming)).perform(click());
            waitFor(withText("Plan the trip"));
        }
    }

    @Test
    public void dashboard_showsUpNextTasksAndOpensTheEditor() throws Exception {
        insertTask("Water the plants", 0);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            // "Up next" sits below the fold: wait for the row to exist, then scroll to it.
            long deadline = android.os.SystemClock.uptimeMillis() + 5_000;
            while (true) {
                try {
                    onView(withText("Water the plants")).perform(scrollTo(), click());
                    break;
                } catch (RuntimeException notYet) {
                    if (android.os.SystemClock.uptimeMillis() > deadline) throw notYet;
                    Thread.sleep(100);
                }
            }
            waitFor(withId(R.id.input_title));
            onView(withId(R.id.input_title)).check(matches(withText("Water the plants")));
        }
    }

    @Test
    public void weekStrip_showsTheTasksOfTheChosenDay() throws Exception {
        java.time.LocalDate today = container.clock().today();
        // Another day of the same Monday-to-Sunday week.
        java.time.LocalDate other = today.getDayOfWeek() == java.time.DayOfWeek.SUNDAY
                ? today.minusDays(1) : today.plusDays(1);
        insertForDay("Only on the other day", other);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openTasksTab();
            String spoken = other.format(java.time.format.DateTimeFormatter.ofPattern(
                    "EEEE d MMMM", java.util.Locale.getDefault()));
            waitFor(withId(R.id.week_strip));
            onView(androidx.test.espresso.matcher.ViewMatchers.withContentDescription(
                    org.hamcrest.Matchers.startsWith(spoken))).perform(click());
            waitFor(withText("Only on the other day"));
        }
    }

    private void insertForDay(String title, java.time.LocalDate day) {
        com.nexora.app.feature.tasks.data.TaskEntity task = new com.nexora.app.feature.tasks.data.TaskEntity();
        task.uuid = java.util.UUID.randomUUID().toString();
        task.title = title;
        task.categoryId = container.database().taskCategoryDao().getAll().get(0).id;
        task.dueDate = (int) day.toEpochDay();
        task.createdAt = 1L;
        task.updatedAt = 1L;
        container.database().taskDao().insert(task);
    }
}
