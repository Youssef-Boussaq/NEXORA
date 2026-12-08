package com.nexora.app.feature.settings.ui;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.feature.finance.domain.AmountError;
import com.nexora.app.feature.finance.domain.AmountInput;
import com.nexora.app.feature.settings.data.ProfileRepository;
import com.nexora.app.feature.settings.domain.ProfileValidator;

/** First launch: an optional name and an optional starting balance. */
public class OnboardingViewModel extends ViewModel {

    /** Problems with what was typed; both null when it can be saved. */
    public static final class Errors {
        public final boolean nameTooLong;
        public final AmountError opening;

        Errors(boolean nameTooLong, AmountError opening) {
            this.nameTooLong = nameTooLong;
            this.opening = opening;
        }
    }

    private final ProfileRepository repository;
    private final MutableLiveData<Errors> errors = new MutableLiveData<>(new Errors(false, null));
    private final MutableLiveData<Event<Boolean>> doneEvents = new MutableLiveData<>();
    private final MutableLiveData<Event<Integer>> messages = new MutableLiveData<>();
    private boolean busy;

    public OnboardingViewModel(@NonNull ProfileRepository repository) {
        this.repository = repository;
    }

    @NonNull public LiveData<Errors> getErrors() { return errors; }
    @NonNull public LiveData<Event<Boolean>> getDoneEvents() { return doneEvents; }
    @NonNull public LiveData<Event<Integer>> getMessages() { return messages; }

    public void start(@NonNull String name, @NonNull String openingText) {
        boolean nameTooLong = ProfileValidator.isNameTooLong(name);
        long opening = 0L;
        AmountError openingError = null;
        if (!openingText.trim().isEmpty()) {
            AmountInput.Result parsed = AmountInput.parse(openingText, true);
            if (parsed.isValid() && parsed.minor != null) {
                opening = parsed.minor;
            } else {
                openingError = parsed.error;
            }
        }
        errors.setValue(new Errors(nameTooLong, openingError));
        if (!nameTooLong && openingError == null) {
            save(name, opening);
        }
    }

    public void skip() {
        save("", 0L);
    }

    private void save(String name, long openingMinor) {
        if (busy) {
            return;
        }
        busy = true;
        repository.completeOnboarding(name, openingMinor, result -> {
            busy = false;
            if (result.isSuccess()) {
                doneEvents.setValue(new Event<>(true));
            } else {
                messages.setValue(new Event<>(R.string.error_generic));
            }
        });
    }
}
