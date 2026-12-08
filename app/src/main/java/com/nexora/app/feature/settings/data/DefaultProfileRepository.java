package com.nexora.app.feature.settings.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.time.Clock;
import com.nexora.app.feature.settings.domain.ProfileValidator;

import java.util.function.Consumer;

public final class DefaultProfileRepository implements ProfileRepository {

    private final UserProfileDao dao;
    private final AppExecutors executors;
    private final Clock clock;
    private final ThemeApplier themeApplier;

    public DefaultProfileRepository(@NonNull UserProfileDao dao, @NonNull AppExecutors executors,
                                    @NonNull Clock clock, @NonNull ThemeApplier themeApplier) {
        this.dao = dao;
        this.executors = executors;
        this.clock = clock;
        this.themeApplier = themeApplier;
    }

    @NonNull
    @Override
    public LiveData<UserProfileEntity> observeProfile() {
        return dao.observe();
    }

    @Override
    public void completeOnboarding(@NonNull String name, long openingBalanceMinor,
                                   @NonNull ResultCallback<Void> callback) {
        if (openingBalanceMinor < 0 || ProfileValidator.isNameTooLong(name)) {
            callback.onResult(Result.failure(new IllegalArgumentException("Invalid profile")));
            return;
        }
        update(profile -> {
            profile.displayName = ProfileValidator.normalizeName(name);
            profile.openingBalanceMinor = openingBalanceMinor;
        }, callback);
    }

    @Override
    public void saveName(@NonNull String name, @NonNull ResultCallback<Void> callback) {
        if (ProfileValidator.isNameTooLong(name)) {
            callback.onResult(Result.failure(new IllegalArgumentException("The name is too long")));
            return;
        }
        update(profile -> profile.displayName = ProfileValidator.normalizeName(name), callback);
    }

    @Override
    public void setThemeMode(@NonNull String themeMode, @NonNull ResultCallback<Void> callback) {
        if (!isThemeMode(themeMode)) {
            callback.onResult(Result.failure(new IllegalArgumentException("Unknown theme " + themeMode)));
            return;
        }
        update(profile -> profile.themeMode = themeMode, result -> {
            if (result.isSuccess()) {
                themeApplier.apply(themeMode);
            }
            callback.onResult(result);
        });
    }

    private static boolean isThemeMode(String mode) {
        return UserProfileEntity.THEME_SYSTEM.equals(mode) || UserProfileEntity.THEME_LIGHT.equals(mode)
                || UserProfileEntity.THEME_DARK.equals(mode);
    }

    /** Reads the row (creating it if needed), changes it and writes it back on the database thread. */
    private void update(Consumer<UserProfileEntity> change, ResultCallback<Void> callback) {
        executors.diskIO().execute(() -> {
            Result<Void> result;
            try {
                long now = clock.nowMillis();
                UserProfileEntity profile = dao.get();
                if (profile == null) {
                    profile = new UserProfileEntity();
                    profile.createdAt = now;
                }
                change.accept(profile);
                profile.updatedAt = now;
                dao.upsert(profile);
                result = Result.success(null);
            } catch (RuntimeException e) {
                result = Result.failure(e);
            }
            Result<Void> finalResult = result;
            executors.mainThread().execute(() -> callback.onResult(finalResult));
        });
    }
}
