package com.nexora.app.feature.settings.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.Observer;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.feature.finance.FakeFinanceRepository;
import com.nexora.app.feature.finance.domain.AmountError;
import com.nexora.app.feature.settings.FakeProfileRepository;
import com.nexora.app.feature.settings.data.UserProfileEntity;
import com.nexora.app.feature.settings.domain.ProfileValidator;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

/** Onboarding and settings logic, plus the name rules they share. */
public class ProfileViewModelsTest {

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    private final FakeProfileRepository profiles = new FakeProfileRepository();
    private final FakeFinanceRepository finance = new FakeFinanceRepository();
    private OnboardingViewModel onboarding;
    private SettingsViewModel settings;
    private boolean done;
    private Integer message;

    @Before
    public void setUp() {
        onboarding = new OnboardingViewModel(profiles);
        onboarding.getDoneEvents().observeForever((Observer<Event<Boolean>>) e -> done |= e.getContentIfNotHandled() != null);
        onboarding.getMessages().observeForever((Observer<Event<Integer>>) e -> message = e.getContentIfNotHandled());
        onboarding.getErrors().observeForever(e -> { });
        settings = new SettingsViewModel(profiles, finance);
        settings.getMessages().observeForever((Observer<Event<Integer>>) e -> message = e.getContentIfNotHandled());
        settings.getProfile().observeForever(p -> { });
        settings.getThemeMode().observeForever(m -> { });
    }

    @Test
    public void nameRules() {
        assertEquals("", ProfileValidator.normalizeName(null));
        assertEquals("A B", ProfileValidator.normalizeName("  A \n  B "));
        assertFalse(ProfileValidator.isNameTooLong(new String(new char[40]).replace('\0', 'a')));
        assertTrue(ProfileValidator.isNameTooLong(new String(new char[41]).replace('\0', 'a')));
    }

    @Test
    public void onboarding_savesNameAndBalance_thenFinishes() {
        onboarding.start("Sara", "1 500,50");
        assertEquals("onboarding:Sara:150050", profiles.writes.get(0));
        assertTrue(done);
    }

    @Test
    public void onboarding_bothFieldsAreOptional() {
        onboarding.start("", "  ");
        assertEquals("onboarding::0", profiles.writes.get(0));
    }

    @Test
    public void onboarding_badInput_showsErrorsAndSavesNothing() {
        onboarding.start(new String(new char[41]).replace('\0', 'a'), "abc");
        assertTrue(onboarding.getErrors().getValue().nameTooLong);
        assertEquals(AmountError.INVALID, onboarding.getErrors().getValue().opening);
        assertTrue(profiles.writes.isEmpty());
        assertFalse(done);
    }

    @Test
    public void onboarding_skip_ignoresWhatWasTyped() {
        onboarding.skip();
        assertEquals("onboarding::0", profiles.writes.get(0));
        assertTrue(done);
    }

    @Test
    public void onboarding_failure_staysOpen() {
        profiles.failNextWrite = true;
        onboarding.start("Sara", "");
        assertFalse(done);
        assertEquals(Integer.valueOf(R.string.error_generic), message);
    }

    @Test
    public void settings_savesTheName_orShowsTheError() {
        settings.saveName("Sara");
        assertEquals("name:Sara", profiles.writes.get(0));
        assertEquals(Integer.valueOf(R.string.settings_name_saved), message);
        settings.saveName(new String(new char[41]).replace('\0', 'a'));
        assertTrue(settings.getNameTooLong().getValue());
        assertEquals(1, profiles.writes.size());
    }

    @Test
    public void settings_themeDefaultsToSystem_andOnlyWritesAChange() {
        profiles.profile.setValue(null); // Room emits null while there is no row
        assertEquals(UserProfileEntity.THEME_SYSTEM, settings.getThemeMode().getValue());
        profiles.setProfile("A", UserProfileEntity.THEME_DARK);
        settings.setThemeMode(UserProfileEntity.THEME_DARK);
        assertTrue(profiles.writes.isEmpty());
        settings.setThemeMode(UserProfileEntity.THEME_LIGHT);
        assertEquals("theme:LIGHT", profiles.writes.get(0));
    }

    @Test
    public void settings_openingBalance() {
        assertEquals(AmountError.NEGATIVE, settings.saveOpeningBalance("-1"));
        assertTrue(finance.openingBalanceCalls.isEmpty());
        assertNull(settings.saveOpeningBalance("25"));
        assertEquals(2_500L, (long) finance.openingBalanceCalls.get(0));
    }
}
