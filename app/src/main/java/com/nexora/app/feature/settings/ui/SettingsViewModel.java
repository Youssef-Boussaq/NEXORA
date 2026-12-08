package com.nexora.app.feature.settings.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.feature.finance.data.FinanceRepository;
import com.nexora.app.feature.finance.domain.AmountError;
import com.nexora.app.feature.finance.domain.AmountInput;
import com.nexora.app.feature.settings.data.ProfileRepository;
import com.nexora.app.feature.settings.data.UserProfileEntity;
import com.nexora.app.feature.settings.domain.ProfileValidator;

/** Settings: name, theme and opening balance. */
public class SettingsViewModel extends ViewModel {

    private final ProfileRepository profiles;
    private final FinanceRepository finance;
    private final LiveData<UserProfileEntity> profile;
    private final MutableLiveData<Boolean> nameTooLong = new MutableLiveData<>(false);
    private final MutableLiveData<AmountError> openingError = new MutableLiveData<>();
    private final MutableLiveData<Event<Integer>> messages = new MutableLiveData<>();

    public SettingsViewModel(@NonNull ProfileRepository profiles, @NonNull FinanceRepository finance) {
        this.profiles = profiles;
        this.finance = finance;
        this.profile = profiles.observeProfile();
    }

    /** May emit null if no profile exists yet. */
    @NonNull public LiveData<UserProfileEntity> getProfile() { return profile; }
    @NonNull public LiveData<Boolean> getNameTooLong() { return nameTooLong; }
    @NonNull public LiveData<AmountError> getOpeningError() { return openingError; }
    @NonNull public LiveData<Event<Integer>> getMessages() { return messages; }

    @NonNull
    public LiveData<String> getThemeMode() {
        return Transformations.map(profile, p -> p == null ? UserProfileEntity.THEME_SYSTEM : p.themeMode);
    }

    public void saveName(@NonNull String name) {
        boolean tooLong = ProfileValidator.isNameTooLong(name);
        nameTooLong.setValue(tooLong);
        if (!tooLong) {
            profiles.saveName(name, result -> messages.setValue(new Event<>(
                    result.isSuccess() ? R.string.settings_name_saved : R.string.error_generic)));
        }
    }

    public void setThemeMode(@NonNull String mode) {
        UserProfileEntity current = profile.getValue();
        if (current != null && current.themeMode.equals(mode)) {
            return;
        }
        profiles.setThemeMode(mode, result -> {
            if (!result.isSuccess()) {
                messages.setValue(new Event<>(R.string.error_generic));
            }
        });
    }

    /** @return the problem with the text, or null when it is being saved */
    @Nullable
    public AmountError saveOpeningBalance(@NonNull String text) {
        AmountInput.Result parsed = AmountInput.parse(text, true);
        openingError.setValue(parsed.error);
        if (!parsed.isValid() || parsed.minor == null) {
            return parsed.error;
        }
        finance.setOpeningBalance(parsed.minor, result -> messages.setValue(new Event<>(
                result.isSuccess() ? R.string.finance_opening_balance_saved : R.string.error_generic)));
        return null;
    }
}
