package com.nexora.app.feature.dashboard.domain;

import androidx.annotation.Nullable;

/**
 * Today's productivity score: half from today's tasks, half from today's habits. When one of the two has
 * nothing planned, the other counts alone, so a day without habits can still reach 100 %.
 */
public final class ProductivityCalculator {

    private ProductivityCalculator() {
    }

    /** @return 0–100 rounded to the nearest whole number, or null when nothing is planned today */
    @Nullable
    public static Integer score(int tasksDone, int tasksTotal, int habitsDone, int habitsDue) {
        boolean hasTasks = tasksTotal > 0;
        boolean hasHabits = habitsDue > 0;
        if (hasTasks && hasHabits) {
            // 50 * done/total + 50 * done/due, as one exact fraction
            long numerator = 50L * tasksDone * habitsDue + 50L * habitsDone * tasksTotal;
            return round(numerator, (long) tasksTotal * habitsDue);
        }
        if (hasTasks) return round(100L * tasksDone, tasksTotal);
        if (hasHabits) return round(100L * habitsDone, habitsDue);
        return null;
    }

    private static int round(long numerator, long denominator) {
        long rounded = (2 * numerator + denominator) / (2 * denominator);
        return (int) Math.max(0, Math.min(100, rounded));
    }
}
