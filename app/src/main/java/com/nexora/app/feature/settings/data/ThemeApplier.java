package com.nexora.app.feature.settings.data;

import androidx.annotation.NonNull;

/** Applies a chosen theme mode to the app. Keeps the repository free of Android UI classes. */
public interface ThemeApplier {

    /** @param themeMode one of the {@code THEME_*} constants of {@link UserProfileEntity}; main thread only */
    void apply(@NonNull String themeMode);
}
