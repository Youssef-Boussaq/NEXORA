package com.nexora.app.feature.finance.domain;

/**
 * Compares spending with a budget limit. All amounts are minor units (centimes), and the comparison uses
 * integer arithmetic only, so exactly 80.00 % or 100.00 % is detected without rounding errors.
 */
public final class BudgetEvaluator {

    public static final int LEVEL_OK = 0;
    /** Spending reached 80 % of the limit. */
    public static final int LEVEL_WARNING = 1;
    /** Spending reached 100 % of the limit. */
    public static final int LEVEL_EXCEEDED = 2;

    private BudgetEvaluator() {
    }

    public static int level(long spentMinor, long limitMinor) {
        if (limitMinor <= 0) {
            return LEVEL_OK;
        }
        if (spentMinor >= limitMinor) {
            return LEVEL_EXCEEDED;
        }
        if (spentMinor * 100 >= limitMinor * 80) {
            return LEVEL_WARNING;
        }
        return LEVEL_OK;
    }

    /** Limit minus spending; negative once the budget is exceeded. */
    public static long remaining(long spentMinor, long limitMinor) {
        return limitMinor - spentMinor;
    }

    /** Percentage of the limit that is spent (rounded to nearest), not capped, e.g. 125 when 25 % over. */
    public static int percentUsed(long spentMinor, long limitMinor) {
        if (limitMinor <= 0 || spentMinor <= 0) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, (spentMinor * 100 + limitMinor / 2) / limitMinor);
    }

    /** The same percentage capped to 0..100 for a progress bar. */
    public static int progress(long spentMinor, long limitMinor) {
        return Math.max(0, Math.min(100, percentUsed(spentMinor, limitMinor)));
    }
}
