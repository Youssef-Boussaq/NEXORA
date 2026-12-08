package com.nexora.app.feature.habits.domain;

import static com.nexora.app.feature.habits.TestHabits.TODAY_EPOCH;
import static com.nexora.app.feature.habits.TestHabits.daily;
import static com.nexora.app.feature.habits.TestHabits.done;
import static com.nexora.app.feature.habits.TestHabits.interval;
import static com.nexora.app.feature.habits.TestHabits.weekly;
import static com.nexora.app.feature.habits.TestHabits.withTarget;
import static org.junit.Assert.assertEquals;

import com.nexora.app.feature.habits.data.HabitEntity;

import org.junit.Test;

import java.time.DayOfWeek;
import java.util.HashMap;
import java.util.Map;

public class StreakCalculatorTest {

    private static StreakCalculator.Streaks streaks(HabitEntity h, Map<Integer, Integer> counts) {
        return StreakCalculator.compute(h, counts, TODAY_EPOCH);
    }

    private static void assertStreaks(int current, int best, StreakCalculator.Streaks s) {
        assertEquals("current", current, s.current);
        assertEquals("best", best, s.best);
    }

    @Test
    public void noCompletions_meansNoStreak() {
        assertStreaks(0, 0, streaks(daily(1, "h", -10), done()));
    }

    @Test
    public void consecutiveDaysEndingToday_countFromToday() {
        assertStreaks(3, 3, streaks(daily(1, "h", -10), done(-2, -1, 0)));
    }

    @Test
    public void todayNotDoneYet_doesNotBreakTheStreak() {
        // Done the three days before today; today is still open.
        assertStreaks(3, 3, streaks(daily(1, "h", -10), done(-3, -2, -1)));
    }

    @Test
    public void aMissedDay_resetsTheCurrentStreak_butKeepsTheBest() {
        // days: -5 -4 -3 done, -2 missed, -1 and 0 done
        assertStreaks(2, 3, streaks(daily(1, "h", -10), done(-5, -4, -3, -1, 0)));
    }

    @Test
    public void missedYesterday_andNothingToday_gives_zero() {
        assertStreaks(0, 2, streaks(daily(1, "h", -10), done(-4, -3)));
    }

    @Test
    public void missedYesterday_butDoneToday_startsOver_atOne() {
        assertStreaks(1, 3, streaks(daily(1, "h", -10), done(-6, -5, -4, 0)));
    }

    @Test
    public void bestStreak_isNotLostWhenTheCurrentOneBreaks() {
        assertStreaks(0, 5, streaks(daily(1, "h", -20), done(-12, -11, -10, -9, -8)));
    }

    @Test
    public void weeklyHabit_daysThatAreNotDueNeitherBreakNorExtendTheStreak() {
        // Mon/Wed/Fri habit. Today is Monday the 16th. Previous due days: Fri 13, Wed 11, Mon 9.
        HabitEntity h = weekly(1, "h", -30, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);
        assertStreaks(3, 3, streaks(h, done(-7, -5, -3))); // Mon 9, Wed 11, Fri 13 done; today open
    }

    @Test
    public void weeklyHabit_aMissedDueDay_breaksIt() {
        HabitEntity h = weekly(1, "h", -30, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);
        // Wed 11 done, Fri 13 missed, Mon 16 (today) done -> the streak restarts at 1.
        assertStreaks(1, 1, streaks(h, done(-5, 0)));
    }

    @Test
    public void weeklyHabit_todayNotDueAndNothingDone_keepsYesterdaysDueDayStreak() {
        HabitEntity h = weekly(1, "h", -30, DayOfWeek.FRIDAY, DayOfWeek.SUNDAY); // today (Monday) is not due
        // Fri 6, Sun 8, Fri 13? offsets: Sun 15 = -1, Fri 13 = -3, Sun 8 = -8, Fri 6 = -10
        assertStreaks(2, 2, streaks(h, done(-3, -1)));
    }

    @Test
    public void intervalHabit_countsOnlyItsDueDays() {
        HabitEntity h = interval(1, "h", -9, 3); // due at -9, -6, -3, 0
        assertStreaks(4, 4, streaks(h, done(-9, -6, -3, 0)));
        assertStreaks(2, 2, streaks(h, done(-6, -3)));   // today (0) still open
        assertStreaks(1, 2, streaks(h, done(-9, -6, 0))); // -3 missed: best 2 kept, current restarts
    }

    @Test
    public void targetHabit_aPartialDayDoesNotCount() {
        HabitEntity h = withTarget(daily(1, "h", -10), 8);
        Map<Integer, Integer> counts = new HashMap<>();
        counts.put((int) (TODAY_EPOCH - 2), 8); // done
        counts.put((int) (TODAY_EPOCH - 1), 5); // partial -> breaks
        counts.put((int) TODAY_EPOCH, 8);       // done
        assertStreaks(1, 1, streaks(h, counts));
    }

    @Test
    public void completionsBeforeTheStartDate_areIgnored() {
        assertStreaks(1, 1, streaks(daily(1, "h", -1), done(-5, -4, -3, 0)));
    }

    @Test
    public void aHabitThatStartsInTheFuture_hasNoStreak() {
        assertStreaks(0, 0, streaks(daily(1, "h", 3), done(0)));
    }

    @Test
    public void startingToday_andDoneToday_isStreakOfOne() {
        assertStreaks(1, 1, streaks(daily(1, "h", 0), done(0)));
    }

    @Test
    public void completionsOnDaysNoLongerDue_doNotCount() {
        // The habit was daily, then edited to Mondays only: old completions on other days stay in the
        // history but must not inflate the streak.
        HabitEntity h = weekly(1, "h", -30, DayOfWeek.MONDAY);
        assertStreaks(2, 2, streaks(h, done(-7, -6, -5, 0))); // Mon 9 and Mon 16 count; -6 and -5 are not Mondays
    }

    @Test
    public void aLongHistory_isComputedCorrectly() {
        int[] offsets = new int[365];
        for (int i = 0; i < 365; i++) offsets[i] = -i; // done every day for a year
        assertStreaks(365, 365, streaks(daily(1, "h", -364), done(offsets)));
    }
}
