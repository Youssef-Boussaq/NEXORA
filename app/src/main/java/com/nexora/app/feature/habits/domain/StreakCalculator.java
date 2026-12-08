package com.nexora.app.feature.habits.domain;

import androidx.annotation.NonNull;

import com.nexora.app.feature.habits.data.HabitEntity;

import java.util.Map;

/**
 * Current and best streaks, counted over the days the habit is due.
 *
 * <ul>
 *   <li>Days the habit is not due neither extend nor break a streak.</li>
 *   <li>A day counts when its count reaches the target.</li>
 *   <li>Today, while still not done, neither counts nor breaks the streak (it can still be done).</li>
 *   <li>Completions on days that are no longer due (after a schedule change) stay in the history but
 *       do not count here.</li>
 * </ul>
 */
public final class StreakCalculator {

    /** The two streak lengths, in due days. */
    public static final class Streaks {
        public final int current;
        public final int best;

        public Streaks(int current, int best) {
            this.current = current;
            this.best = best;
        }
    }

    private StreakCalculator() {
    }

    /** @param counts completion count per epoch day for this habit */
    @NonNull
    public static Streaks compute(@NonNull HabitEntity habit, @NonNull Map<Integer, Integer> counts, long today) {
        int run = 0;
        int best = 0;
        for (long day = habit.startDate; day <= today; day++) {
            if (!HabitSchedule.isScheduledOn(habit, day)) {
                continue;
            }
            Integer count = counts.get((int) day);
            if (count != null && HabitRules.isDone(habit, count)) {
                run++;
                best = Math.max(best, run);
            } else if (day != today) {
                run = 0;
            }
        }
        return new Streaks(run, best);
    }
}
