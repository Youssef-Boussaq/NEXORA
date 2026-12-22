package com.nexora.app.feature.finance.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.core.money.CurrencyCode;
import com.nexora.app.core.time.Clock;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.data.FinanceRepository;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;
import com.nexora.app.feature.finance.domain.TransactionType;
import com.nexora.app.feature.finance.domain.TransactionValidationResult;
import com.nexora.app.feature.finance.domain.TransactionValidator;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Logic of the add/edit transaction sheet. Survives rotation; the form lives here, not in the views. */
public class TransactionEditorViewModel extends ViewModel {

    private final FinanceRepository repository;
    private final Clock clock;
    private final LiveData<List<FinanceCategoryEntity>> categories;
    private final MutableLiveData<TransactionForm> form = new MutableLiveData<>();
    private final MutableLiveData<TransactionValidationResult> errors =
            new MutableLiveData<>(TransactionValidationResult.valid());
    private final MutableLiveData<Boolean> editing = new MutableLiveData<>(false);
    private final MutableLiveData<Event<Boolean>> closeEvents = new MutableLiveData<>();
    private final MutableLiveData<Event<Integer>> messages = new MutableLiveData<>();

    private final LiveData<List<com.nexora.app.feature.finance.data.AccountEntity>> accounts;
    private List<FinanceCategoryEntity> knownCategories = Collections.emptyList();
    private boolean started;
    private boolean busy;
    @Nullable private FinanceTransactionEntity original;

    public TransactionEditorViewModel(@NonNull FinanceRepository repository,
                                      @NonNull com.nexora.app.feature.finance.data.FinancePlusRepository plus,
                                      @NonNull Clock clock) {
        this.repository = repository;
        this.accounts = plus.observeAccounts();
        this.clock = clock;
        this.categories = repository.observeCategories();
        TransactionForm initial = new TransactionForm();
        initial.date = (int) clock.today().toEpochDay();
        form.setValue(initial);
    }

    /**
     * Loads the transaction to edit, or prepares a new one when {@code transactionId} is 0.
     * Runs only once, so rotation keeps what the user typed.
     */
    public void start(long transactionId, @NonNull TransactionType presetType) {
        if (started) {
            return;
        }
        started = true;
        if (transactionId == 0L) {
            TransactionForm f = copyForm();
            f.type = presetType;
            if (!isValidChoice(f.categoryId, presetType)) {
                List<FinanceCategoryEntity> options = categoriesOfType(presetType);
                f.categoryId = options.isEmpty() ? 0 : options.get(0).id;
            }
            publish(f);
            return;
        }
        repository.loadTransaction(transactionId, result -> {
            if (result.isSuccess() && result.getValue() != null) {
                original = result.getValue();
                editing.setValue(true);
                form.setValue(fromEntity(original));
            } else {
                messages.setValue(new Event<>(R.string.error_transaction_not_found));
                closeEvents.setValue(new Event<>(true));
            }
        });
    }

    @NonNull public LiveData<List<com.nexora.app.feature.finance.data.AccountEntity>> getAccounts() { return accounts; }

    public void setAccount(long accountId) {
        TransactionForm f = copyForm();
        if (f.accountId != accountId) {
            f.accountId = accountId;
            form.setValue(f);
        }
    }

    @NonNull public LiveData<TransactionForm> getForm() { return form; }
    @NonNull public LiveData<TransactionValidationResult> getErrors() { return errors; }
    @NonNull public LiveData<Boolean> isEditing() { return editing; }
    @NonNull public LiveData<List<FinanceCategoryEntity>> getCategories() { return categories; }
    @NonNull public LiveData<Event<Boolean>> getCloseEvents() { return closeEvents; }
    @NonNull public LiveData<Event<Integer>> getMessages() { return messages; }

    /** Categories of the chosen type, in display order. */
    @NonNull
    public List<FinanceCategoryEntity> categoriesOfType(@NonNull TransactionType type) {
        List<FinanceCategoryEntity> result = new ArrayList<>();
        for (FinanceCategoryEntity c : knownCategories) {
            if (c.type == type) result.add(c);
        }
        return result;
    }

    /** Remembers the categories and picks a default when none is chosen (or the chosen one is the wrong type). */
    public void onCategoriesLoaded(@NonNull List<FinanceCategoryEntity> loaded) {
        knownCategories = loaded;
        TransactionForm f = copyForm();
        if (!isValidChoice(f.categoryId, f.type)) {
            List<FinanceCategoryEntity> options = categoriesOfType(f.type);
            f.categoryId = options.isEmpty() ? 0 : options.get(0).id;
            publish(f);
        }
    }

    /** Switching between income and expense also switches to a category of the new type. */
    public void setType(@NonNull TransactionType type) {
        TransactionForm f = copyForm();
        if (f.type != type) {
            f.type = type;
            List<FinanceCategoryEntity> options = categoriesOfType(type);
            f.categoryId = options.isEmpty() ? 0 : options.get(0).id;
            clearErrors();
            publish(f);
        }
    }

    public void setAmountText(@NonNull String text) {
        TransactionForm f = copyForm();
        if (!f.amountText.equals(text)) {
            f.amountText = text;
            clearErrors();
            publish(f);
        }
    }

    public void setCategory(long categoryId) {
        TransactionForm f = copyForm();
        if (f.categoryId != categoryId) {
            f.categoryId = categoryId;
            clearErrors();
            publish(f);
        }
    }

    public void setDate(int epochDay) {
        TransactionForm f = copyForm();
        if (f.date != epochDay) {
            f.date = epochDay;
            clearErrors();
            publish(f);
        }
    }

    public void setNote(@NonNull String note) {
        TransactionForm f = copyForm();
        if (!f.note.equals(note)) {
            f.note = note;
            clearErrors();
            publish(f);
        }
    }

    public void save() {
        if (busy) {
            return;
        }
        TransactionForm f = copyForm();
        FinanceCategoryEntity category = findCategory(f.categoryId);
        TransactionValidationResult validation = TransactionValidator.validate(
                f.amountText, f.type, category, f.date, clock.today(), f.note);
        errors.setValue(validation);
        if (!validation.isValid() || validation.amountMinor == null) {
            return;
        }

        FinanceTransactionEntity entity = original != null ? original.copy() : new FinanceTransactionEntity();
        entity.type = f.type;
        entity.amountMinor = validation.amountMinor;
        entity.currency = CurrencyCode.DEFAULT.code();
        entity.categoryId = f.categoryId;
        entity.accountId = f.accountId;
        entity.date = f.date;
        entity.note = f.note.trim();

        busy = true;
        repository.saveTransaction(entity, result -> {
            busy = false;
            if (result.isSuccess()) {
                closeEvents.setValue(new Event<>(true));
            } else {
                messages.setValue(new Event<>(R.string.error_generic));
            }
        });
    }

    public void delete() {
        if (original == null || busy) {
            return;
        }
        busy = true;
        repository.deleteTransaction(original.id, result -> {
            busy = false;
            if (result.isSuccess()) {
                closeEvents.setValue(new Event<>(true));
            } else {
                messages.setValue(new Event<>(R.string.error_generic));
            }
        });
    }

    /** Today's date, for the editor's date chips. */
    @NonNull
    public LocalDate today() {
        return clock.today();
    }

    @NonNull
    private TransactionForm fromEntity(@NonNull FinanceTransactionEntity t) {
        TransactionForm f = new TransactionForm();
        f.type = t.type;
        f.amountText = com.nexora.app.core.money.Money.ofMinor(t.amountMinor, CurrencyCode.DEFAULT)
                .toBigDecimal().toPlainString();
        f.categoryId = t.categoryId;
        f.accountId = t.accountId;
        f.date = t.date;
        f.note = t.note;
        return f;
    }

    private boolean isValidChoice(long categoryId, TransactionType type) {
        FinanceCategoryEntity c = findCategory(categoryId);
        return c != null && c.type == type;
    }

    @Nullable
    private FinanceCategoryEntity findCategory(long id) {
        for (FinanceCategoryEntity c : knownCategories) {
            if (c.id == id) return c;
        }
        return null;
    }

    @NonNull
    private TransactionForm copyForm() {
        TransactionForm f = form.getValue();
        return f == null ? new TransactionForm() : f.copy();
    }

    private void publish(@NonNull TransactionForm f) {
        form.setValue(f);
    }

    private void clearErrors() {
        TransactionValidationResult current = errors.getValue();
        if (current != null && !current.isValid()) {
            errors.setValue(TransactionValidationResult.valid());
        }
    }
}
