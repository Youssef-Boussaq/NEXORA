package com.nexora.app.core.time;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

public class ClockTest {

    @Test
    public void today_usesClockZone_notUtc() {
        // 23:30 on March 16 in Casablanca is still March 16 locally.
        FakeClock clock = new FakeClock(LocalDateTime.of(2026, 3, 16, 23, 30), ZoneId.of("Africa/Casablanca"));
        assertEquals(LocalDate.of(2026, 3, 16), clock.today());
    }

    @Test
    public void today_afterMidnight_rollsToNextDay() {
        FakeClock clock = new FakeClock(LocalDateTime.of(2026, 3, 16, 23, 59), ZoneId.of("Africa/Casablanca"));
        clock.advanceMillis(2 * 60 * 1000L);
        assertEquals(LocalDate.of(2026, 3, 17), clock.today());
    }

    @Test
    public void today_sameInstantDifferentZones_canDiffer() {
        // 01:00 on March 17 in Tokyo is 16:00 on March 16 in UTC.
        FakeClock tokyo = new FakeClock(LocalDateTime.of(2026, 3, 17, 1, 0), ZoneId.of("Asia/Tokyo"));
        FakeClock utc = new FakeClock(LocalDateTime.of(2026, 3, 16, 16, 0), ZoneId.of("UTC"));
        assertEquals(tokyo.nowMillis(), utc.nowMillis());
        assertEquals(LocalDate.of(2026, 3, 17), tokyo.today());
        assertEquals(LocalDate.of(2026, 3, 16), utc.today());
    }

    @Test
    public void deviceClock_todayMatchesSystemDate() {
        DeviceClock clock = new DeviceClock();
        LocalDate before = LocalDate.now();
        LocalDate today = clock.today();
        LocalDate after = LocalDate.now();
        assertTrue(!today.isBefore(before) && !today.isAfter(after));
    }
}
