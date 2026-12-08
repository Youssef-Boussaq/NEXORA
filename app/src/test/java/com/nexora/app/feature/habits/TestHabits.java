package com.nexora.app.feature.habits;

import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.habits.domain.HabitFrequency;
import com.nexora.app.feature.habits.domain.HabitSchedule;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/** Builders for habit test data. The reference "today" is Monday 2026-03-16. */
public final class TestHabits {

    public static final LocalDate TODAY = LocalDate.of(2026, 3, 16);
    public static final long TODAY_EPOCH = TODAY.toEpochDay();

    private TestHabits() {
    }

    /** A daily habit that started {@code startOffset} days from today (negative = in the past). */
    public static HabitEntity daily(long id, String name, int startOffset) {
        HabitEntity h = new HabitEntity();
        h.id = id;
        h.uuid = "uuid-" + id;
        h.name = name;
        h.startDate = (int) (TODAY_EPOCH + startOffset);
        h.createdAt = 1L;
        h.updatedAt = 1L;
        return h;
    }

    public static HabitEntity weekly(long id, String name, int startOffset, DayOfWeek... days) {
        HabitEntity h = daily(id, name, startOffset);
        h.frequencyType = HabitFrequency.WEEKLY_DAYS;
        int mask = 0;
        for (DayOfWeek d : days) mask |= HabitSchedule.dayBit(d);
        h.daysOfWeekMask = mask;
        return h;
    }

    public static HabitEntity interval(long id, String name, int startOffset, int everyDays) {
        HabitEntity h = daily(id, name, startOffset);
        h.frequencyType = HabitFrequency.INTERVAL;
        h.intervalDays = everyDays;
        return h;
    }

    public static HabitEntity withTarget(HabitEntity h, int target) {
        h.targetCount = target;
        return h;
    }

    /** Completion counts per day, given as offsets from today, each done once: done(-2, -1, 0). */
    public static Map<Integer, Integer> done(int... dayOffsets) {
        Map<Integer, Integer> counts = new HashMap<>();
        for (int offset : dayOffsets) counts.put((int) (TODAY_EPOCH + offset), 1);
        return counts;
    }

    public static HabitCompletionEntity completion(long habitId, int dayOffset, int count) {
        HabitCompletionEntity c = new HabitCompletionEntity();
        c.habitId = habitId;
        c.date = (int) (TODAY_EPOCH + dayOffset);
        c.count = count;
        return c;
    }
}
