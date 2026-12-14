package com.nexora.app.feature.security.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.os.SystemClock;
import android.view.View;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.espresso.matcher.ViewMatchers;

import com.nexora.app.MainActivity;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.TestLock;
import com.nexora.app.TestProfile;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.security.domain.AutoLockTimeout;
import com.nexora.app.feature.tasks.data.TaskEntity;

import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** The app lock on a real device: the lock screen, wrong PINs, setting the PIN up and "Forgot PIN". */
@RunWith(AndroidJUnit4.class)
public class LockFlowTest {

    private static final String PIN = "2468";

    private AppContainer container;

    @Before
    public void start() {
        container = NexoraApp.container(ApplicationProvider.getApplicationContext());
        TestProfile.markOnboarded(container);
        TestLock.reset(container);
    }

    @After
    public void putTheLockBack() {
        TestLock.reset(container);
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

    private static void waitUntilGone(int id) throws InterruptedException {
        long deadline = SystemClock.uptimeMillis() + 15_000;
        while (true) {
            try {
                onView(withId(id)).check(matches(withEffectiveVisibility(ViewMatchers.Visibility.GONE)));
                return;
            } catch (RuntimeException | AssertionError notYet) {
                if (SystemClock.uptimeMillis() > deadline) throw notYet;
                Thread.sleep(100);
            }
        }
    }

    private static void typePin(String pin) {
        int[] keys = {R.id.key_0, R.id.key_1, R.id.key_2, R.id.key_3, R.id.key_4,
                R.id.key_5, R.id.key_6, R.id.key_7, R.id.key_8, R.id.key_9};
        for (char c : pin.toCharArray()) {
            onView(withId(keys[c - '0'])).perform(click());
        }
    }

    private void openSecuritySettings() throws InterruptedException {
        waitFor(withId(R.id.button_settings));
        onView(withId(R.id.button_settings)).perform(click());
        waitFor(withId(R.id.button_security));
        onView(withId(R.id.button_security)).perform(scrollTo(), click());
        waitFor(withId(R.id.switch_app_lock));
    }

    @Test
    public void withoutAPin_noLockScreenAppears() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            waitFor(withId(R.id.bottom_nav));
            onView(withId(R.id.lock_screen)).check(matches(withEffectiveVisibility(ViewMatchers.Visibility.GONE)));
        }
    }

    @Test
    public void aLockedApp_asksForThePin_andOpensWithTheRightOne() throws Exception {
        TestLock.enable(container, PIN);
        TestLock.lockNow(container);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            waitFor(withId(R.id.lock_title));
            typePin(PIN);
            waitUntilGone(R.id.lock_screen);
            waitFor(withId(R.id.bottom_nav));
        }
    }

    @Test
    public void aWrongPin_isRefused_andTellsHowManyTriesAreLeft() throws Exception {
        TestLock.enable(container, PIN);
        TestLock.lockNow(container);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            waitFor(withId(R.id.lock_title));
            typePin("1357");
            waitFor(allOf(withId(R.id.lock_error), withText(containsString("Wrong PIN. 4 tries left"))));
            onView(withId(R.id.lock_screen)).check(matches(isDisplayed()));
            typePin(PIN); // the right PIN still works right after
            waitUntilGone(R.id.lock_screen);
        }
    }

    @Test
    public void afterFiveWrongPins_theKeysArePausedWithACountdown() throws Exception {
        TestLock.enable(container, PIN);
        TestLock.lockNow(container);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            waitFor(withId(R.id.lock_title));
            // Each try is checked in the background: wait for its answer before typing the next one.
            for (int triesLeft = 4; triesLeft >= 1; triesLeft--) {
                typePin("1357");
                waitFor(allOf(withId(R.id.lock_error), withText(containsString("Wrong PIN. " + triesLeft))));
            }
            typePin("1357");
            waitFor(allOf(withId(R.id.lock_error), withText(containsString("Try again in 0:"))));
        }
    }

    @Test
    public void leavingTheApp_locksItAgain_whenTheTimeoutIsImmediate() throws Exception {
        TestLock.enable(container, PIN);
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync(
                () -> container.appLock().setTimeout(AutoLockTimeout.IMMEDIATELY));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            waitFor(withId(R.id.bottom_nav));
            scenario.moveToState(Lifecycle.State.CREATED); // to the background
            scenario.moveToState(Lifecycle.State.RESUMED); // and back
            waitFor(withId(R.id.lock_title));
            typePin(PIN);
            waitUntilGone(R.id.lock_screen);
        }
    }

    @Test
    public void setUp_turnOnTheLock_withChecksOnTheNewPin() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openSecuritySettings();
            onView(withId(R.id.switch_app_lock)).perform(click());
            waitFor(withId(R.id.input_new_pin));

            onView(withId(R.id.input_new_pin)).inRoot(isDialog()).perform(replaceText(PIN), closeSoftKeyboard());
            onView(withId(R.id.input_repeat_pin)).inRoot(isDialog()).perform(replaceText("2469"), closeSoftKeyboard());
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
            waitFor(withText(R.string.pin_error_mismatch));
            assertFalse(container.appLock().isEnabled());

            onView(withId(R.id.input_repeat_pin)).inRoot(isDialog()).perform(replaceText(PIN), closeSoftKeyboard());
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
            waitFor(withText(R.string.pin_enabled));
            waitFor(withId(R.id.security_options));
            assertTrue(container.appLock().isEnabled());
        }
    }

    @Test
    public void turnOffTheLock_needsThePin() throws Exception {
        TestLock.enable(container, PIN);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openSecuritySettings();
            onView(withId(R.id.switch_app_lock)).perform(click());
            waitFor(withId(R.id.input_current_pin));
            onView(withId(R.id.input_current_pin)).inRoot(isDialog()).perform(replaceText("1357"), closeSoftKeyboard());
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
            waitFor(withText(R.string.pin_error_wrong_current));
            assertTrue(container.appLock().isEnabled());

            onView(withId(R.id.input_current_pin)).inRoot(isDialog()).perform(replaceText(PIN), closeSoftKeyboard());
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
            waitFor(withText(R.string.pin_disabled));
            assertFalse(container.appLock().isEnabled());
        }
    }

    @Test
    public void forgotPin_erasesEverything_andStartsAgainAtOnboarding() throws Exception {
        TaskEntity task = new TaskEntity();
        task.uuid = "forgot-pin-test";
        task.title = "Secret task";
        task.categoryId = container.database().taskCategoryDao().getAll().get(0).id;
        task.createdAt = 1L;
        task.updatedAt = 1L;
        task.id = container.database().taskDao().insert(task);
        TestLock.enable(container, PIN);
        TestLock.lockNow(container);

        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            waitFor(withId(R.id.button_forgot));
            onView(withId(R.id.button_forgot)).perform(click());
            onView(withText(R.string.lock_erase_confirm)).inRoot(isDialog()).perform(click());

            waitFor(withId(R.id.button_start)); // the first-launch screen, in a fresh activity
            assertFalse(container.appLock().isEnabled());
            assertEquals(0, container.database().taskDao().getFutureReminders(0L).size());
            assertTrue(container.database().taskDao().getById(task.id) == null);
            assertFalse(container.database().taskCategoryDao().getAll().isEmpty()); // defaults are back
        }
    }
}
