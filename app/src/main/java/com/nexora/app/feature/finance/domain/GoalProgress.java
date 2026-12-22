package com.nexora.app.feature.finance.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.feature.finance.data.SavingsGoalEntity;

import java.time.LocalDate;

/** How far a savings goal has come, and what it takes to finish it on time. */
public final class GoalProgress {

    /** 0 to 100, rounded down so "100" always means the goal is reached. */
    public final int percent;
    public final long remainingMinor;
    public final boolean reached;
    /** Days left until the target date, negative when it passed; null without a date. */
    @Nullable public final Integer daysLeft;
    /** Amount to put aside each month to arrive on time; null when there is no date, it passed or the goal is reached. */
    @Nullable public final Long monthlyNeededMinor;

    private GoalProgress(int percent, long remainingMinor, boolean reached, @Nullable Integer daysLeft,
                         @Nullable Long monthlyNeededMinor) {
        this.percent = percent;
        this.remainingMinor = remainingMinor;
        this.reached = reached;
        this.daysLeft = daysLeft;
        this.monthlyNeededMinor = monthlyNeededMinor;
    }

    @NonNull
    public static GoalProgress of(@NonNull SavingsGoalEntity goal, @NonNull LocalDate today) {
        long target = Math.max(1L, goal.targetMinor);
        long saved = Math.max(0L, goal.savedMinor);
        boolean reached = saved >= target;
        int percent = reached ? 100 : (int) Math.min(99L, saved * 100L / target);
        long remaining = Math.max(0L, target - saved);
        Integer daysLeft = null;
        Long monthly = null;
        if (goal.targetDate != null) {
            daysLeft = (int) (goal.targetDate - today.toEpochDay());
            if (!reached && daysLeft > 0) {
                long months = Math.max(1L, (daysLeft + 29L) / 30L); // whole months, at least one
                monthly = (remaining + months - 1) / months;        // rounded up so it is never too little
            }
        }
        return new GoalProgress(percent, remaining, reached, daysLeft, monthly);
    }
}
