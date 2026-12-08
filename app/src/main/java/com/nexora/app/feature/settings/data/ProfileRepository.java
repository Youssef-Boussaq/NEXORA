package com.nexora.app.feature.settings.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.nexora.app.core.common.ResultCallback;

/** The single local profile: name and theme. Callbacks run on the main thread. */
public interface ProfileRepository {

    /** Emits the profile, or {@code null} until onboarding has been completed or skipped. */
    @NonNull
    LiveData<UserProfileEntity> observeProfile();

    /** Creates the profile row. Skipping onboarding is the same call with an empty name and zero balance. */
    void completeOnboarding(@NonNull String name, long openingBalanceMinor, @NonNull ResultCallback<Void> callback);

    void saveName(@NonNull String name, @NonNull ResultCallback<Void> callback);

    /** Stores the theme and applies it immediately. */
    void setThemeMode(@NonNull String themeMode, @NonNull ResultCallback<Void> callback);
}
