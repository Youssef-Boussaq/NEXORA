package com.nexora.app.feature.settings.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;

import android.content.res.Configuration;
import android.os.SystemClock;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.nexora.app.MainActivity;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.TestProfile;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.settings.data.UserProfileEntity;

import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicInteger;

/** First launch and the settings screen, against the real database. */
@RunWith(AndroidJUnit4.class)
public class ProfileFlowTest {

    private AppContainer container;

    @Before
    public void startFresh() {
        container = NexoraApp.container(ApplicationProvider.getApplicationContext());
        androidx.sqlite.db.SupportSQLiteDatabase sql = container.database().getOpenHelper().getWritableDatabase();
        sql.execSQL("DELETE FROM user_profile");
        sql.execSQL("DELETE FROM task");
        sql.execSQL("DELETE FROM habit");
        sql.execSQL("DELETE FROM budget");
        sql.execSQL("DELETE FROM transactions");
    }

    @After
    public void restoreTheme() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(
                () -> container.themeStore().apply(UserProfileEntity.THEME_SYSTEM));
        TestProfile.markOnboarded(container);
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

    private UserProfileEntity storedProfile() {
        return container.database().userProfileDao().get();
    }

    @Test
    public void firstLaunch_asksForTheName_andGreetsWithIt() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            waitFor(withText(R.string.onboarding_title));
            onView(withId(R.id.input_name)).perform(replaceText("Sara"), closeSoftKeyboard());
            onView(withId(R.id.input_opening)).perform(replaceText("250"), closeSoftKeyboard());
            onView(withId(R.id.button_start)).perform(scrollTo(), click());

            waitFor(allOf(withId(R.id.greeting), withText("Welcome back, Sara")));
            assertEquals(25_000L, storedProfile().openingBalanceMinor);
        }
        // The next launch goes straight to the Dashboard.
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            waitFor(allOf(withId(R.id.greeting), withText("Welcome back, Sara")));
        }
    }

    @Test
    public void firstLaunch_canBeSkipped() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            waitFor(withText(R.string.onboarding_title));
            onView(withId(R.id.button_skip)).perform(scrollTo(), click());
            waitFor(allOf(withId(R.id.greeting), withText(R.string.dashboard_greeting)));
            assertEquals("", storedProfile().displayName);
        }
    }

    @Test
    public void settings_changeTheNameAndTheTheme() throws Exception {
        TestProfile.markOnboarded(container);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            waitFor(withId(R.id.button_settings));
            onView(withId(R.id.button_settings)).perform(click());
            waitFor(withId(R.id.button_save_name));
            onView(withId(R.id.input_name)).perform(replaceText("Nadia"), closeSoftKeyboard());
            onView(withId(R.id.button_save_name)).perform(scrollTo(), click());
            waitFor(withText(R.string.settings_name_saved));
            assertEquals("Nadia", storedProfile().displayName);

            onView(withId(R.id.theme_dark)).perform(scrollTo(), click());
            long deadline = SystemClock.uptimeMillis() + 5_000;
            AtomicInteger night = new AtomicInteger();
            do {
                Thread.sleep(200);
                scenario.onActivity(activity -> night.set(
                        activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK));
            } while (night.get() != Configuration.UI_MODE_NIGHT_YES && SystemClock.uptimeMillis() < deadline);
            assertEquals(Configuration.UI_MODE_NIGHT_YES, night.get());
            assertEquals(UserProfileEntity.THEME_DARK, storedProfile().themeMode);
        }
    }

    @Test
    public void dashboard_withNothingPlanned_saysSo() throws Exception {
        TestProfile.markOnboarded(container);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            waitFor(withText(R.string.dashboard_productivity_none));
        }
    }
}
