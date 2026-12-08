package com.nexora.app.feature.settings;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.common.ResultCallback;
import com.nexora.app.feature.settings.data.ProfileRepository;
import com.nexora.app.feature.settings.data.UserProfileEntity;

import java.util.ArrayList;
import java.util.List;

/** In-memory {@link ProfileRepository} that answers synchronously and records every write. */
public final class FakeProfileRepository implements ProfileRepository {

    public final MutableLiveData<UserProfileEntity> profile = new MutableLiveData<>();
    public final List<String> writes = new ArrayList<>();
    public boolean failNextWrite;

    public void setProfile(String name, String theme) {
        UserProfileEntity p = new UserProfileEntity();
        p.displayName = name;
        p.themeMode = theme;
        profile.setValue(p);
    }

    @NonNull
    @Override
    public LiveData<UserProfileEntity> observeProfile() {
        return profile;
    }

    @Override
    public void completeOnboarding(@NonNull String name, long openingBalanceMinor, @NonNull ResultCallback<Void> callback) {
        finish("onboarding:" + name + ":" + openingBalanceMinor, callback);
    }

    @Override
    public void saveName(@NonNull String name, @NonNull ResultCallback<Void> callback) {
        finish("name:" + name, callback);
    }

    @Override
    public void setThemeMode(@NonNull String themeMode, @NonNull ResultCallback<Void> callback) {
        finish("theme:" + themeMode, callback);
    }

    private void finish(String write, ResultCallback<Void> callback) {
        if (failNextWrite) {
            failNextWrite = false;
            callback.onResult(Result.failure(new RuntimeException("boom")));
            return;
        }
        writes.add(write);
        callback.onResult(Result.success(null));
    }
}
