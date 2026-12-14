package com.nexora.app.feature.backup.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.containsString;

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
import com.nexora.app.feature.backup.data.BackupPrefs;

import org.hamcrest.Matcher;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * The Backup and export screen. Choosing a file is done by Android's own picker, which Espresso cannot drive,
 * so these tests cover everything up to that point; the file work itself is tested in BackupRestoreTest.
 */
@RunWith(AndroidJUnit4.class)
public class DataFlowTest {

    @Before
    public void start() {
        AppContainer container = NexoraApp.container(ApplicationProvider.getApplicationContext());
        TestProfile.markOnboarded(container);
        TestLock.reset(container);
        new BackupPrefs(ApplicationProvider.getApplicationContext()).setLastBackupAtMillis(0L);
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

    private void openDataScreen() throws InterruptedException {
        waitFor(withId(R.id.button_settings));
        onView(withId(R.id.button_settings)).perform(click());
        waitFor(withId(R.id.button_data));
        onView(withId(R.id.button_data)).perform(scrollTo(), click());
        waitFor(withId(R.id.button_create_backup));
    }

    @Test
    public void theScreen_offersBackupRestoreAndTheTwoExports() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openDataScreen();
            onView(withId(R.id.last_backup)).check(matches(withText(R.string.backup_never)));
            onView(withId(R.id.button_restore)).check(matches(isEnabled()));
            onView(withId(R.id.button_export_transactions)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.button_export_tasks)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.progress)).check(matches(withEffectiveVisibility(ViewMatchers.Visibility.INVISIBLE)));
        }
    }

    @Test
    public void createBackup_passwordFieldsAppearOnlyWhenAsked_andAreChecked() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openDataScreen();
            onView(withId(R.id.button_create_backup)).perform(click());
            waitFor(withId(R.id.switch_protect));
            onView(withId(R.id.password_fields)).inRoot(isDialog())
                    .check(matches(withEffectiveVisibility(ViewMatchers.Visibility.GONE)));

            onView(withId(R.id.switch_protect)).inRoot(isDialog()).perform(click());
            waitFor(withId(R.id.input_password));

            onView(withId(R.id.input_password)).inRoot(isDialog()).perform(replaceText("short"), closeSoftKeyboard());
            onView(withId(R.id.input_repeat)).inRoot(isDialog()).perform(replaceText("short"), closeSoftKeyboard());
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
            waitFor(withText(R.string.backup_error_password_short));

            onView(withId(R.id.input_password)).inRoot(isDialog()).perform(replaceText("long enough pw"), closeSoftKeyboard());
            onView(withId(R.id.input_repeat)).inRoot(isDialog()).perform(replaceText("long enough px"), closeSoftKeyboard());
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
            waitFor(withText(R.string.backup_error_password_mismatch));

            onView(withText(R.string.action_cancel)).inRoot(isDialog()).perform(click());
            onView(withId(R.id.button_create_backup)).check(matches(isDisplayed())); // still on the screen, nothing saved
            onView(withId(R.id.last_backup)).check(matches(withText(R.string.backup_never)));
        }
    }

    @Test
    public void theLastBackupDate_isShown() throws Exception {
        new BackupPrefs(ApplicationProvider.getApplicationContext())
                .setLastBackupAtMillis(System.currentTimeMillis() - 3_600_000L);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openDataScreen();
            onView(withId(R.id.last_backup)).check(matches(withText(containsString("Last backup:"))));
        }
    }
}
