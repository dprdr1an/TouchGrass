package com.touchgrass.app.util;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formats server timestamps (UTC instants) for display in the device's timezone. */
public final class TimeFormat {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US);
    private static final DateTimeFormatter MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US);

    private TimeFormat() { }

    /** "Just now", "12 min ago", "1 hour ago", "Yesterday", "3 days ago", "Mon, Mar 2". */
    public static String relative(Instant then, Instant now, ZoneId zone) {
        Duration d = Duration.between(then, now);
        long minutes = Math.max(0, d.toMinutes());
        if (minutes < 1) return "Just now";
        if (minutes < 60) return minutes + " min ago";
        long hours = minutes / 60;
        LocalDate today = now.atZone(zone).toLocalDate();
        LocalDate day = then.atZone(zone).toLocalDate();
        if (day.equals(today)) return hours == 1 ? "1 hour ago" : hours + " hours ago";
        if (day.equals(today.minusDays(1))) return "Yesterday";
        long days = java.time.temporal.ChronoUnit.DAYS.between(day, today);
        if (days < 7) return days + " days ago";
        return then.atZone(zone).format(DAY);
    }

    /** "Today, 11:59 PM", "Tomorrow, 3:00 PM", or "Sat, Mar 7, 3:00 PM". */
    public static String deadline(Instant due, Instant now, ZoneId zone) {
        ZonedDateTime d = due.atZone(zone);
        LocalDate today = now.atZone(zone).toLocalDate();
        String time = d.format(TIME);
        if (d.toLocalDate().equals(today)) return "Today, " + time;
        if (d.toLocalDate().equals(today.plusDays(1))) return "Tomorrow, " + time;
        return d.format(DAY) + ", " + time;
    }

    /** "Today", "Yesterday" or "Mon, Mar 2". */
    public static String day(Instant instant, Instant now, ZoneId zone) {
        LocalDate today = now.atZone(zone).toLocalDate();
        LocalDate day = instant.atZone(zone).toLocalDate();
        if (day.equals(today)) return "Today";
        if (day.equals(today.minusDays(1))) return "Yesterday";
        return instant.atZone(zone).format(DAY);
    }

    /** "March 2025" */
    public static String monthYear(Instant instant, ZoneId zone) {
        return instant.atZone(zone).format(MONTH_YEAR);
    }

    /**
     * The device's IANA timezone for the server's "today" (deadlines, streaks). Fixed-offset
     * IDs some devices report ("GMT+08:00") become the equivalent "Etc/GMT-8".
     */
    public static String deviceTimeZoneId(java.util.TimeZone tz) {
        String id = tz.getID();
        if (id.contains("/") || "UTC".equals(id)) return id;
        int minutes = tz.getRawOffset() / 60_000;
        if (minutes == 0) return "UTC";
        if (minutes % 60 != 0) return "UTC";
        int hours = minutes / 60;
        // POSIX Etc zones invert the sign: UTC+8 is "Etc/GMT-8".
        return "Etc/GMT" + (hours > 0 ? "-" : "+") + Math.abs(hours);
    }

    /** Fraction (0-100) of the time between start and end that has passed. */
    public static int elapsedPercent(Instant start, Instant end, Instant now) {
        long total = Duration.between(start, end).toMillis();
        if (total <= 0) return 100;
        long done = Duration.between(start, now).toMillis();
        return (int) Math.max(0, Math.min(100, done * 100 / total));
    }
}
