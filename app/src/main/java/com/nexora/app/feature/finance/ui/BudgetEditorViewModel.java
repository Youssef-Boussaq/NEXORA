package com.nexora.app.feature.finance.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.nexora.app.R;
import com.nexora.app.core.common.Event;
import com.nexora.app.core.money.CurrencyCode;
import com.nexora.app.core.money.Money;
import com.nexora.app.feature.finance.data.BudgetEntity;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.data.FinanceRepository;
import com.nexora.app.feature.finance.domain.AmountError;
import com.nexora.app.feature.finance.domain.AmountInput;
import com.nexora.app.feature.finance.domain.TransactionType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Logic of the add/edit budget sheet: which categories are still free this month, and saving the limit. */
public class BudgetEditorViewModel extends ViewModel {

    /** A choice in the category list; {@code categoryId == BudgetEntity.OVERALL} is "all expenses". */
    public static final class Option {
        public final long categoryId;
        /** The category name, or null for the overall budget (the UI shows a localized label). */
        @Nullable public final String name;

        Option(long categoryId, @Nullable String name) {
            this.categoryId = categoryId;
            this.name = name;
        }
    }

    /** What the form holds right now. */
    public static final class Form {
        public final long categoryId;
        @NonNull public final String limitText;

        Form(long categoryId, @NonNull String limitText) {
            this.categoryId = categoryId;
            this.limitText = limitText;
        }
    }

    private final FinanceRepository repository;
    private final LiveData<List<FinanceCategoryEntity>> categories;
    private final LiveData<List<BudgetEntity>> budgets;
    private final MutableLiveData<Form> form = new MutableLiveData<>(new Form(BudgetEntity.OVERALL, ""));
    private final MediatorLiveData<List<Option>> options = new MediatorLiveData<>();
    private final MutableLiveData<AmountError> limitError = new MutableLiveData<>();
    private final MutableLiveData<Boolean> editing = new MutableLiveData<>(false);
    private final MutableLiveData<Event<Boolean>> closeEvents = new MutableLiveData<>();
    private final MutableLiveData<Event<Integer>> messages = new MutableLiveData<>();

    private int month;
    private boolean started;
    private boolean busy;
    @Nullable private BudgetEntity original;

    public BudgetEditorViewModel(@NonNull FinanceRepository repository) {
        this.repository = repository;
        this.categories = repository.observeCategories();
        this.budgets = repository.observeBudgets();
        options.addSource(categories, ignored -> rebuildOptions());
        options.addSource(budgets, ignored -> rebuildOptions());
    }

    /** @param budgetId the budget to edit, or 0 to create one for {@code month} (year * 100 + month) */
    public void start(long budgetId, int month) {
        if (started) {
            return;
        }
        started = true;
        this.month = month;
        if (budgetId == 0L) {
            rebuildOptions();
            return;
        }
        repository.loadBudget(budgetId, result -> {
            if (result.isSuccess() && result.getValue() != null) {
                original = result.getValue();
                this.month = original.month;
                editing.setValue(true);
                form.setValue(new Form(original.categoryId, Money.ofMinor(original.limitMinor, CurrencyCode.DEFAULT)
                        .toBigDecimal().toPlainString()));
                rebuildOptions();
            } else {
                messages.setValue(new Event<>(R.string.error_budget_not_found));
                closeEvents.setValue(new Event<>(true));
            }
        });
    }

    @NonNull public LiveData<Form> getForm() { return form; }
    @NonNull public LiveData<List<Option>> getOptions() { return options; }
    @NonNull public LiveData<AmountError> getLimitError() { return limitError; }
    @NonNull public LiveData<Boolean> isEditing() { return editing; }
    @NonNull public LiveData<Event<Boolean>> getCloseEvents() { return closeEvents; }
    @NonNull public LiveData<Event<Integer>> getMessages() { return messages; }

    public int getMonth() {
        return month;
    }

    public void setCategory(long categoryId) {
        Form f = form.getValue();
        if (f != null && f.categoryId != categoryId) {
            form.setValue(new Form(categoryId, f.limitText));
        }
    }

    public void setLimitText(@NonNull String text) {
        Form f = form.getValue();
        if (f != null && !f.limitText.equals(text)) {
            form.setValue(new Form(f.categoryId, text));
            if (limitError.getValue() != null) {
                limitError.setValue(null);
            }
        }
    }

    public void save() {
        Form f = form.getValue();
        if (f == null || busy) {
            return;
        }
        AmountInput.Result parsed = AmountInput.parse(f.limitText, false);
        limitError.setValue(parsed.error);
        if (!parsed.isValid() || parsed.minor == null) {
            return;
        }
        BudgetEntity entity = original != null ? original.copy() : new BudgetEntity();
        entity.month = month;
        entity.categoryId = original != null ? original.categoryId : f.categoryId;
        entity.limitMinor = parsed.minor;

        busy = true;
        repository.saveBudget(entity, result -> {
            busy = false;
            if (result.isSuccess()) {
                closeEvents.setValue(new Event<>(true));
            } else {
                // The only expected failure is a duplicate: that category already has a budget this month.
                messages.setValue(new Event<>(R.string.error_budget_exists));
            }
        });
    }

    public void delete() {
        if (original == null || busy) {
            return;
        }
        busy = true;
        repository.deleteBudget(original.id, result -> {
            busy = false;
            if (result.isSuccess()) {
                closeEvents.setValue(new Event<>(true));
            } else {
                messages.setValue(new Event<>(R.string.error_generic));
            }
        });
    }

    /** Overall (if not yet set) plus the expense categories that have no budget this month; fixed when editing. */
    private void rebuildOptions() {
        List<FinanceCategoryEntity> allCategories = categories.getValue();
        List<BudgetEntity> allBudgets = budgets.getValue();
        if (allCategories == null || allBudgets == null || month == 0) {
            return;
        }
        List<Option> result = new ArrayList<>();
        if (original != null) {
            result.add(new Option(original.categoryId, nameOf(original.categoryId, allCategories)));
            options.setValue(result);
            return;
        }
        Set<Long> taken = new HashSet<>();
        for (BudgetEntity b : allBudgets) {
            if (b.month == month) taken.add(b.categoryId);
        }
        if (!taken.contains(BudgetEntity.OVERALL)) {
            result.add(new Option(BudgetEntity.OVERALL, null));
        }
        for (FinanceCategoryEntity c : allCategories) {
            if (c.type == TransactionType.EXPENSE && !taken.contains(c.id)) {
                result.add(new Option(c.id, c.name));
            }
        }
        options.setValue(result);
        // Keep the selection valid: move to the first free option if the chosen one is taken.
        Form f = form.getValue();
        boolean stillFree = false;
        for (Option o : result) {
            stillFree |= f != null && o.categoryId == f.categoryId;
        }
        if (!stillFree && !result.isEmpty() && f != null) {
            form.setValue(new Form(result.get(0).categoryId, f.limitText));
        }
    }

    @Nullable
    private static String nameOf(long categoryId, List<FinanceCategoryEntity> all) {
        for (FinanceCategoryEntity c : all) {
            if (c.id == categoryId) return c.name;
        }
        return null;
    }
}
