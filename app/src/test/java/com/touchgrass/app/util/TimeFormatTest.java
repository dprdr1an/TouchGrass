package com.touchgrass.app.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.TimeZone;

public class TimeFormatTest {

    private static final ZoneId MANILA = ZoneId.of("Asia/Manila");
    private static final Instant NOW = Instant.parse("2026-03-02T02:00:00Z"); // Mon 10:00 Manila

    @Test
    public void relativeTimes() {
        assertEquals("Just now", TimeFormat.relative(NOW.minusSeconds(20), NOW, MANILA));
        assertEquals("12 min ago", TimeFormat.relative(NOW.minusSeconds(12 * 60), NOW, MANILA));
        assertEquals("1 hour ago", TimeFormat.relative(NOW.minusSeconds(3600), NOW, MANILA));
        assertEquals("Yesterday", TimeFormat.relative(NOW.minusSeconds(20 * 3600), NOW, MANILA));
        assertEquals("3 days ago", TimeFormat.relative(NOW.minusSeconds(3 * 86400), NOW, MANILA));
        assertEquals("Sun, Feb 1", TimeFormat.relative(Instant.parse("2026-02-01T02:00:00Z"), NOW, MANILA));
    }

    @Test
    public void deadlinesInLocalTime() {
        assertEquals("Today, 11:59 PM", TimeFormat.deadline(Instant.parse("2026-03-02T15:59:00Z"), NOW, MANILA));
        assertEquals("Tomorrow, 3:00 PM", TimeFormat.deadline(Instant.parse("2026-03-03T07:00:00Z"), NOW, MANILA));
        assertEquals("Thu, Mar 5, 10:00 AM", TimeFormat.deadline(Instant.parse("2026-03-05T02:00:00Z"), NOW, MANILA));
    }

    @Test
    public void elapsedPercentIsClamped() {
        Instant start = NOW.minusSeconds(3600);
        assertEquals(50, TimeFormat.elapsedPercent(start, NOW.plusSeconds(3600), NOW));
        assertEquals(100, TimeFormat.elapsedPercent(start, NOW.minusSeconds(1), NOW));
        assertEquals(0, TimeFormat.elapsedPercent(NOW.plusSeconds(10), NOW.plusSeconds(100), NOW));
    }

    @Test
    public void deviceTimezoneIsAlwaysAnIanaName() {
        assertEquals("Asia/Manila", TimeFormat.deviceTimeZoneId(TimeZone.getTimeZone("Asia/Manila")));
        assertEquals("Etc/GMT-8", TimeFormat.deviceTimeZoneId(TimeZone.getTimeZone("GMT+08:00")));
        assertEquals("Etc/GMT+5", TimeFormat.deviceTimeZoneId(TimeZone.getTimeZone("GMT-05:00")));
        assertEquals("UTC", TimeFormat.deviceTimeZoneId(TimeZone.getTimeZone("UTC")));
    }
}
