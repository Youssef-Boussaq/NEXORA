package com.nexora.app.feature.finance.data;

import androidx.annotation.Nullable;

/**
 * Shows a budget alert to the user. The repository decides WHEN to alert; this interface decides HOW,
 * which keeps the repository free of Android classes and easy to test.
 */
public interface BudgetAlertNotifier {

    /**
     * @param budgetId     stable id of the budget, so a newer alert replaces an older one for it
     * @param categoryName the expense category, or null for the overall monthly budget
     * @param level        {@link com.nexora.app.feature.finance.domain.BudgetEvaluator#LEVEL_WARNING} or LEVEL_EXCEEDED
     */
    void notifyBudget(long budgetId, @Nullable String categoryName, int level, long spentMinor, long limitMinor);
}
