package com.nexora.app;

import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.settings.data.UserProfileEntity;

/** UI tests that are not about the first launch need an existing profile, or onboarding covers the app. */
public final class TestProfile {

    private TestProfile() {
    }

    /** Call from a test thread: writes a blank, already-onboarded profile. */
    public static void markOnboarded(AppContainer container) {
        UserProfileEntity profile = new UserProfileEntity();
        profile.createdAt = 1L;
        profile.updatedAt = 1L;
        container.database().userProfileDao().upsert(profile);
    }
}
