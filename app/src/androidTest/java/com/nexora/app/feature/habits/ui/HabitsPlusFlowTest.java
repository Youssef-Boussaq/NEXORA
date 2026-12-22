package com.nexora.app.feature.habits.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.os.SystemClock;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.matcher.ViewMatchers;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.nexora.app.MainActivity;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.TestLock;
import com.nexora.app.TestProfile;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitEntity;

import org.hamcrest.Matcher;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.UUID;

/** Habit reminders in the editor, adding several at once, notes and the year view. */
@RunWith(AndroidJUnit4.class)
public class HabitsPlusFlowTest {

    private AppContainer container;

    @Before
    public void start() {
        container = NexoraApp.container(ApplicationProvider.getApplicationContext());
        TestProfile.markOnboarded(container);
        TestLock.reset(container);
        InstrumentationRegistry.getInstrumentation().getUiAutomation().grantRuntimePermission(
                ApplicationProvider.getApplicationContext().getPackageName(), Manifest.permission.POST_NOTIFICATIONS);
        container.database().getOpenHelper().getWritableDatabase().execSQL("DELETE FROM habit");
    }

    private long insertHabit(String name, int target, String unit) {
        HabitEntity h = new HabitEntity();
        h.uuid = UUID.randomUUID().toString();
        h.name = name;
        h.targetCount = target;
        h.targetUnit = unit;
        h.startDate = (int) container.clock().today().minusDays(20).toEpochDay();
        h.createdAt = container.clock().nowMillis();
        h.updatedAt = h.createdAt;
        return container.database().habitDao().insert(h);
    }

    private void insertToday(long habitId, int count) {
        HabitCompletionEntity c = new HabitCompletionEntity();
        c.habitId = habitId;
        c.date = (int) container.clock().today().toEpochDay();
        c.count = count;
        c.completedAt = container.clock().nowMillis();
        container.database().habitDao().upsertCompletion(c);
    }

    private int todayCount(long habitId) {
        HabitCompletionEntity c = container.database().habitDao().getCompletion(habitId,
                (int) container.clock().today().toEpochDay());
        return c == null ? 0 : c.count;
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

    private static void openHabitsTab() throws InterruptedException {
        onView(withId(R.id.habitsFragment)).perform(click());
        waitFor(withId(R.id.fab_add_habit));
    }

    @Test
    public void aReminder_isSetInTheEditor_andSavedWithTheHabit() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openHabitsTab();
            onView(withId(R.id.fab_add_habit)).perform(click());
            onView(withId(R.id.input_name)).perform(replaceText("Stretch"), closeSoftKeyboard());
            onView(withId(R.id.switch_reminder)).perform(scrollTo(), click());
            waitForVisible(withId(R.id.button_reminder_time));
            onView(withId(R.id.reminder_help)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitFor(withText("Stretch"));

            HabitEntity saved = container.database().habitDao().getAll().get(0);
            assertEquals(Integer.valueOf(20 * 60), saved.reminderTime); // the default time
            long deadline = SystemClock.uptimeMillis() + 10_000;
            while (!hasAlarm(saved.id) && SystemClock.uptimeMillis() < deadline) Thread.sleep(100);
            assertTrue("an alarm is planned", hasAlarm(saved.id));
        }
    }

    private boolean hasAlarm(long habitId) {
        android.content.Context context = ApplicationProvider.getApplicationContext();
        android.content.Intent intent = new android.content.Intent(context,
                com.nexora.app.core.notification.HabitReminderReceiver.class)
                .setAction(com.nexora.app.core.notification.HabitReminderReceiver.ACTION_HABIT_REMINDER)
                .setData(android.net.Uri.parse("nexora://habit/" + habitId));
        return android.app.PendingIntent.getBroadcast(context, (int) habitId + 1_000_000, intent,
                android.app.PendingIntent.FLAG_NO_CREATE | android.app.PendingIntent.FLAG_IMMUTABLE) != null;
    }

    @Test
    public void aHabitWithoutAReminder_hidesTheTimeButton() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openHabitsTab();
            onView(withId(R.id.fab_add_habit)).perform(click());
            waitForVisible(withId(R.id.switch_reminder));
            onView(withId(R.id.button_reminder_time)).check(matches(
                    withEffectiveVisibility(ViewMatchers.Visibility.GONE)));
        }
    }

    @Test
    public void pressAndHold_addsSeveralAtOnce_forAHabitWithANumberGoal() throws Exception {
        long id = insertHabit("Drink water", 8, "glasses");
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openHabitsTab();
            waitFor(withText("Drink water"));
            onView(withId(R.id.habit_check)).perform(longClick());
            waitFor(withId(R.id.input_value));

            onView(withId(R.id.input_value)).inRoot(isDialog()).perform(replaceText("0"), closeSoftKeyboard());
            onView(withText(R.string.habit_amount_add)).inRoot(isDialog()).perform(click());
            waitFor(withText(R.string.habit_amount_invalid));

            onView(withId(R.id.input_value)).inRoot(isDialog()).perform(replaceText("5"), closeSoftKeyboard());
            onView(withText(R.string.habit_amount_add)).inRoot(isDialog()).perform(click());
            long deadline = SystemClock.uptimeMillis() + 10_000;
            while (todayCount(id) != 5 && SystemClock.uptimeMillis() < deadline) Thread.sleep(100);
            assertEquals(5, todayCount(id));

            // adding more than is left stops at the goal
            onView(withId(R.id.habit_check)).perform(longClick());
            waitFor(withId(R.id.input_value));
            onView(withId(R.id.input_value)).inRoot(isDialog()).perform(replaceText("50"), closeSoftKeyboard());
            onView(withText(R.string.habit_amount_add)).inRoot(isDialog()).perform(click());
            deadline = SystemClock.uptimeMillis() + 10_000;
            while (todayCount(id) != 8 && SystemClock.uptimeMillis() < deadline) Thread.sleep(100);
            assertEquals(8, todayCount(id));
        }
    }

    @Test
    public void aSimpleHabit_hasNoAmountDialog_andAHoldCountsAsATap() throws Exception {
        long id = insertHabit("Read", 1, "");
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openHabitsTab();
            waitFor(withText("Read"));
            onView(withId(R.id.habit_check)).perform(longClick());
            Thread.sleep(800);
            onView(withId(R.id.input_value)).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
            onView(withId(R.id.fab_add_habit)).check(matches(isDisplayed())); // still the list
            long deadline = SystemClock.uptimeMillis() + 10_000;
            while (todayCount(id) != 1 && SystemClock.uptimeMillis() < deadline) Thread.sleep(100);
            assertEquals(1, todayCount(id)); // like any press on a button without a hold action
        }
    }

    @Test
    public void aNote_isAddedByPressingAndHoldingADay_andShowsInTheNotesList() throws Exception {
        long id = insertHabit("Run", 1, "");
        insertToday(id, 1);
        String day = String.valueOf(container.clock().today().getDayOfMonth());
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openHabitsTab();
            onView(withText("Run")).perform(click());
            waitFor(withId(R.id.calendar));
            onView(allOf(withText(day), isDescendantOfA(withId(R.id.calendar)))).perform(scrollTo(), longClick());
            waitFor(withId(R.id.input_value));
            onView(withId(R.id.input_value)).inRoot(isDialog()).perform(replaceText("Ran 5 km in the rain"), closeSoftKeyboard());
            onView(withText(R.string.action_save)).inRoot(isDialog()).perform(click());

            waitForVisible(withText(containsString("Ran 5 km in the rain")));
            onView(withId(R.id.notes_list)).perform(scrollTo()).check(matches(withText(containsString("Ran 5 km in the rain"))));
            HabitCompletionEntity record = container.database().habitDao().getCompletion(id,
                    (int) container.clock().today().toEpochDay());
            assertEquals("Ran 5 km in the rain", record.note);
        }
    }

    @Test
    public void pressingAndHoldingADayWithoutProgress_asksToMarkItFirst() throws Exception {
        insertHabit("Run", 1, "");
        String day = String.valueOf(container.clock().today().getDayOfMonth());
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openHabitsTab();
            onView(withText("Run")).perform(click());
            waitFor(withId(R.id.calendar));
            onView(allOf(withText(day), isDescendantOfA(withId(R.id.calendar)))).perform(scrollTo(), longClick());
            waitFor(withText(R.string.habit_note_needs_checkin));
        }
    }

    @Test
    public void theYearView_isOnTheDetailScreen() throws Exception {
        long id = insertHabit("Run", 1, "");
        insertToday(id, 1);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openHabitsTab();
            onView(withText("Run")).perform(click());
            waitFor(withId(R.id.calendar));
            onView(withId(R.id.year_heatmap)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.year_heatmap)).check(matches(withContentDescription(containsString("Past year: 1 of"))));
            assertNotNull(container.database().habitDao().getById(id));
        }
    }
}
