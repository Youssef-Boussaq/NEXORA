package com.nexora.app.feature.tasks.domain;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

public class ReminderPlannerTest {

    private static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");
    private static final LocalDate DAY = LocalDate.of(2026, 3, 20);
    private static final int DAY_EPOCH = (int) DAY.toEpochDay();

    private static long millis(LocalDateTime dateTime) {
        return dateTime.atZone(ZONE).toInstant().toEpochMilli();
    }

    @Test
    public void atTime_usesTheStartTime() {
        long expected = millis(DAY.atTime(14, 30));
        assertEquals(expected, ReminderPlanner.computeReminderAt(DAY_EPOCH, 14 * 60 + 30, ReminderOffset.AT_TIME, ZONE));
    }

    @Test
    public void withoutStartTime_isBasedOnNineInTheMorning() {
        long expected = millis(DAY.atTime(9, 0));
        assertEquals(expected, ReminderPlanner.computeReminderAt(DAY_EPOCH, null, ReminderOffset.AT_TIME, ZONE));
    }

    @Test
    public void offsets_subtractTheRightAmount() {
        long base = millis(DAY.atTime(10, 0));
        assertEquals(base - 15 * 60_000L,
                ReminderPlanner.computeReminderAt(DAY_EPOCH, 10 * 60, ReminderOffset.MINUTES_15, ZONE));
        assertEquals(base - 60 * 60_000L,
                ReminderPlanner.computeReminderAt(DAY_EPOCH, 10 * 60, ReminderOffset.HOUR_1, ZONE));
        assertEquals(millis(DAY.minusDays(1).atTime(10, 0)),
                ReminderPlanner.computeReminderAt(DAY_EPOCH, 10 * 60, ReminderOffset.DAY_1, ZONE));
    }

    @Test
    public void inferOffset_isTheInverseOfCompute() {
        for (ReminderOffset offset : ReminderOffset.values()) {
            long reminderAt = ReminderPlanner.computeReminderAt(DAY_EPOCH, 8 * 60 + 5, offset, ZONE);
            assertEquals(offset, ReminderPlanner.inferOffset(DAY_EPOCH, 8 * 60 + 5, reminderAt, ZONE));
        }
    }

    @Test
    public void inferOffset_unknownDifference_fallsBackToAtTime() {
        long odd = millis(DAY.atTime(10, 0)) - 7 * 60_000L;
        assertEquals(ReminderOffset.AT_TIME, ReminderPlanner.inferOffset(DAY_EPOCH, 10 * 60, odd, ZONE));
    }

    @Test
    public void inferOffset_survivesChangingTheStartTimeBecauseItUsesTheNewBase() {
        // A reminder created "1 hour before 10:00" no longer matches once the start time moves to 12:00.
        long reminderAt = ReminderPlanner.computeReminderAt(DAY_EPOCH, 10 * 60, ReminderOffset.HOUR_1, ZONE);
        assertEquals(ReminderOffset.AT_TIME.minutes() + 180,
                (millis(DAY.atTime(12, 0)) - reminderAt) / 60_000L);
        assertEquals(ReminderOffset.AT_TIME, ReminderPlanner.inferOffset(DAY_EPOCH, 12 * 60, reminderAt, ZONE));
    }
}
