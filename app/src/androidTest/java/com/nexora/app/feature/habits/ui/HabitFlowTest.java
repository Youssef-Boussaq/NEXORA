package com.nexora.app.feature.habits.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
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
import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitEntity;

import org.hamcrest.Matcher;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.UUID;

/**
 * Drives the real Habits screens against the real database. Turn device animations off before running
 * (see CLAUDE.md). Repository writes finish on a background thread, so assertions poll briefly.
 */
@RunWith(AndroidJUnit4.class)
public class HabitFlowTest {

    private AppContainer container;

    @Before
    public void emptyTheHabitTables() {
        container = NexoraApp.container(ApplicationProvider.getApplicationContext());
        TestProfile.markOnboarded(container);
        // Deleting habits cascades to their completion history.
        container.database().getOpenHelper().getWritableDatabase().execSQL("DELETE FROM habit");
    }

    private long insertHabit(String name, int startOffsetDays) {
        HabitEntity h = new HabitEntity();
        h.uuid = UUID.randomUUID().toString();
        h.name = name;
        h.startDate = (int) container.clock().today().plusDays(startOffsetDays).toEpochDay();
        h.createdAt = container.clock().nowMillis();
        h.updatedAt = h.createdAt;
        return container.database().habitDao().insert(h);
    }

    private void insertCompletion(long habitId, int dayOffset) {
        HabitCompletionEntity c = new HabitCompletionEntity();
        c.habitId = habitId;
        c.date = (int) container.clock().today().plusDays(dayOffset).toEpochDay();
        c.count = 1;
        c.completedAt = container.clock().nowMillis();
        container.database().habitDao().upsertCompletion(c);
    }

    private int countHabits() {
        try (android.database.Cursor cursor = container.database().getOpenHelper().getReadableDatabase()
                .query("SELECT COUNT(*) FROM habit")) {
            cursor.moveToFirst();
            return cursor.getInt(0);
        }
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

    private static void openHabitsTab() throws InterruptedException {
        onView(withId(R.id.habitsFragment)).perform(click());
        waitFor(withId(R.id.fab_add_habit));
    }

    @Test
    public void emptyList_invitesYouToAddTheFirstHabit() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openHabitsTab();
            waitFor(withText(R.string.habits_empty_first_title));
        }
    }

    @Test
    public void addHabit_thenCheckItAndUndo_updatesTheStreak() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openHabitsTab();
            onView(withId(R.id.fab_add_habit)).perform(click());
            onView(withId(R.id.input_name)).perform(replaceText("Read daily"), closeSoftKeyboard());
            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitFor(withText("Read daily"));
            waitFor(withText(R.string.habit_streak_none));

            // Check it: the streak becomes 1 day and the button offers to undo.
            onView(withId(R.id.habit_check)).perform(click());
            waitFor(withText("1-day streak"));
            onView(withId(R.id.habit_check)).check(matches(withContentDescription(containsString("Undo"))));
            onView(withId(R.id.summary_text)).check(matches(withText("1 of 1 habits done today")));

            // Undo.
            onView(withId(R.id.habit_check)).perform(click());
            waitFor(withText(R.string.habit_streak_none));
            onView(withId(R.id.habit_check)).check(matches(withContentDescription(containsString("Mark"))));
        }
    }

    @Test
    public void aHabitWithADailyTarget_fillsStepByStep() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openHabitsTab();
            onView(withId(R.id.fab_add_habit)).perform(click());
            onView(withId(R.id.input_name)).perform(replaceText("Drink water"), closeSoftKeyboard());
            onView(withId(R.id.switch_target)).perform(scrollTo(), click());
            onView(withId(R.id.input_target)).perform(scrollTo(), replaceText("2"), closeSoftKeyboard());
            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitFor(withText("Drink water"));

            onView(withId(R.id.habit_check)).check(matches(withContentDescription(containsString("0 of 2"))));
            onView(withId(R.id.habit_check)).perform(click());
            waitFor(allOf(withId(R.id.habit_check), withContentDescription(containsString("1 of 2"))));
            onView(withId(R.id.habit_check)).perform(click());
            waitFor(allOf(withId(R.id.habit_check), withContentDescription(containsString("Undo"))));
            onView(withId(R.id.habit_streak)).check(matches(withText("1-day streak")));
        }
    }

    @Test
    public void saveWithoutAName_showsAnErrorAndStaysOnTheEditor() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openHabitsTab();
            onView(withId(R.id.fab_add_habit)).perform(click());
            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitFor(withText(R.string.error_habit_name_required));
            onView(withId(R.id.input_name)).check(matches(isDisplayed()));
            assertEquals(0, countHabits());
        }
    }

    @Test
    public void specificDays_withNoDaySelected_isRejected() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openHabitsTab();
            onView(withId(R.id.fab_add_habit)).perform(click());
            onView(withId(R.id.input_name)).perform(replaceText("Gym"), closeSoftKeyboard());
            onView(withText(R.string.habit_frequency_weekly)).perform(scrollTo(), click());
            // Monday to Friday are pre-selected: switch them all off.
            for (DayOfWeek day : new DayOfWeek[]{DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                    DayOfWeek.THURSDAY, DayOfWeek.FRIDAY}) {
                onView(withText(day.getDisplayName(TextStyle.SHORT, Locale.getDefault()))).perform(scrollTo(), click());
            }
            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitFor(withId(R.id.days_hint));
            assertEquals(0, countHabits());
        }
    }

    @Test
    public void habitDetail_showsStreaksAndTheMonthCalendar() throws Exception {
        long id = insertHabit("Meditate", -10);
        insertCompletion(id, -2);
        insertCompletion(id, -1);
        insertCompletion(id, 0);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openHabitsTab();
            waitFor(withText("Meditate"));
            waitFor(withText("3-day streak"));
            onView(withText("Meditate")).perform(click());

            waitFor(withId(R.id.calendar));
            onView(withId(R.id.habit_name)).check(matches(withText("Meditate")));
            onView(allOf(withId(R.id.tile_current), isDisplayed())).check(matches(withContentDescription("Current streak: 3")));
            onView(withId(R.id.tile_total)).check(matches(withContentDescription("Total completions: 3")));
            onView(withId(R.id.week_dots)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void archivingFromTheMenu_hidesTheHabit_andItReturnsWhenArchivedAreShown() throws Exception {
        long id = insertHabit("Old routine", -5);
        insertCompletion(id, -1);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openHabitsTab();
            waitFor(withText("Old routine"));
            onView(withId(R.id.habit_more)).perform(click());
            onView(withText(R.string.action_archive)).perform(click());
            waitFor(withText(R.string.habit_archived)); // the confirmation snackbar

            // History is kept while archived.
            assertEquals(1, container.database().habitDao().countCompletions(id));

            onView(withId(R.id.action_show_archived)).perform(click());
            waitFor(withText("Old routine"));
            waitFor(allOf(withId(R.id.header_text), withText(R.string.habits_section_archived)));
        }
    }

    @Test
    public void deletingAHabit_asksForConfirmation_andRemovesItsHistory() throws Exception {
        long id = insertHabit("Throwaway", -5);
        insertCompletion(id, -1);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openHabitsTab();
            waitFor(withText("Throwaway"));

            onView(withId(R.id.habit_more)).perform(click());
            onView(withText(R.string.action_delete)).perform(click());
            onView(withText(R.string.habit_delete_title)).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withText(R.string.action_cancel)).inRoot(isDialog()).perform(click());
            onView(withText("Throwaway")).check(matches(isDisplayed()));
            assertEquals(1, countHabits());

            onView(withId(R.id.habit_more)).perform(click());
            onView(withText(R.string.action_delete)).perform(click());
            onView(withText(R.string.action_delete)).inRoot(isDialog()).perform(click());
            waitFor(withText(R.string.habits_empty_first_title));
            assertEquals(0, countHabits());
            assertEquals(0, container.database().habitDao().countCompletions(id));
            onView(withId(R.id.habit_list)).check(matches(not(isDisplayed())));
        }
    }
}
