package com.touchgrass.app.util;

import com.touchgrass.app.model.ActivityItem;
import com.touchgrass.app.model.Challenge;
import com.touchgrass.app.model.DayBucket;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

/** Text for the Progress and Challenges screens, kept pure so it is unit-testable. */
public final class ProgressText {

    private ProgressText() { }

    /** 0 → "0m", 45 → "45m", 240 → "4h", 270 → "4h 30m". */
    public static String duration(int minutes) {
        if (minutes < 60) return Math.max(0, minutes) + "m";
        int h = minutes / 60;
        int m = minutes % 60;
        return m == 0 ? h + "h" : h + "h " + m + "m";
    }

    /** Live timer: 65 → "1:05", 3909 → "1:05:09". */
    public static String clock(long seconds) {
        long s = Math.max(0, seconds);
        long h = s / 3600;
        long m = (s % 3600) / 60;
        long sec = s % 60;
        return h > 0 ? String.format(Locale.US, "%d:%02d:%02d", h, m, sec) : String.format(Locale.US, "%d:%02d", m, sec);
    }

    /** "1h 30m of 2h goal". */
    public static String goal(int totalMinutes, int goalMinutes) {
        return duration(totalMinutes) + " of " + duration(goalMinutes) + " goal";
    }

    /** "45m to go" or "Goal reached". */
    public static String remaining(int totalMinutes, int goalMinutes) {
        int left = goalMinutes - totalMinutes;
        return left <= 0 ? "Goal reached" : duration(left) + " to go";
    }

    /**
     * The accessible description of the weekly chart (also shown as text under it), e.g.
     * "Outdoor time by day: Mon 10m, Tue 0m, … Most on Mon (10m)."
     */
    public static String chartSummary(List<DayBucket> days) {
        if (days == null || days.isEmpty()) return "No days to show.";
        StringBuilder sb = new StringBuilder("Outdoor time by day: ");
        DayBucket best = null;
        for (int i = 0; i < days.size(); i++) {
            DayBucket d = days.get(i);
            if (i > 0) sb.append(", ");
            sb.append(dayName(d)).append(' ').append(duration(d.getOutdoorMinutes()));
            if (d.getOutdoorMinutes() > 0 && (best == null || d.getOutdoorMinutes() > best.getOutdoorMinutes())) best = d;
        }
        sb.append(". ");
        if (best == null) sb.append("No outdoor time logged yet this week.");
        else sb.append("Most on ").append(dayName(best)).append(" (").append(duration(best.getOutdoorMinutes())).append(").");
        return sb.toString();
    }

    public static String dayName(DayBucket d) {
        return d.getDate().getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.US);
    }

    /** Single-letter chart label: "M", "T", "W"… */
    public static String dayInitial(DayBucket d) {
        return dayName(d).substring(0, 1);
    }

    /** One line for the "Your journey" list. */
    public static String activityTitle(ActivityItem a) {
        String type = a.getType() == null ? "" : a.getType();
        switch (type) {
            case ActivityItem.QUEST_COMPLETED: return "Completed " + orElse(a.getQuestTitle(), "a quest");
            case ActivityItem.QUEST_ACCEPTED: return "Accepted " + orElse(a.getQuestTitle(), "a quest");
            case ActivityItem.QUEST_EXPIRED: return orElse(a.getQuestTitle(), "A quest") + " expired";
            case ActivityItem.ACHIEVEMENT_UNLOCKED: return "Unlocked " + orElse(a.getAchievementName(), "a badge");
            case ActivityItem.LEVEL_UP: return a.getLevel() == null ? "Leveled up" : "Reached level " + a.getLevel();
            case ActivityItem.OUTDOOR_SESSION_FINISHED:
                return "Logged " + duration(a.getMinutes() == null ? 0 : a.getMinutes()) + " outside";
            case ActivityItem.CHALLENGE_JOINED: return "Joined " + orElse(a.getChallengeTitle(), "a challenge");
            default: return "Activity";
        }
    }

    /** "+150 XP" or "Self-reported" for sessions, otherwise "". */
    public static String activityDetail(ActivityItem a) {
        if (ActivityItem.OUTDOOR_SESSION_FINISHED.equals(a.getType())) return "Self-reported";
        return a.getXpDelta() > 0 ? "+" + a.getXpDelta() + " XP" : "";
    }

    /** "1 joined" / "12 joined". */
    public static String participants(int count) {
        return count + " joined";
    }

    /** "3/5" or, for minute goals, "1h 30m / 4h". */
    public static String challengeProgress(String metric, int current, int target) {
        if ("outdoor_minutes".equals(metric)) return duration(current) + " / " + duration(target);
        if ("xp_earned".equals(metric)) return String.format(Locale.US, "%,d / %,d XP", current, target);
        return current + " / " + target;
    }

    private static final DateTimeFormatter SHORT_DAY = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US);

    /**
     * Card timing line: "Ends today", "1 day left", "5 days left", "Starts Mon, Mar 9" or
     * "Ended Sun, Mar 8". Uses the device zone for "today"; the server owns the actual window.
     */
    public static String challengeTiming(Challenge c, Instant now, ZoneId zone) {
        if (Challenge.UPCOMING.equals(c.getStatus())) return "Starts " + c.getStartsAt().atZone(zone).format(SHORT_DAY);
        if (c.isEnded() || !c.getEndsAt().isAfter(now)) return "Ended " + c.getEndsAt().atZone(zone).format(SHORT_DAY);
        LocalDate today = now.atZone(zone).toLocalDate();
        // The end instant is exclusive: a challenge ending at midnight ends "yesterday" in local terms.
        LocalDate last = c.getEndsAt().minusMillis(1).atZone(zone).toLocalDate();
        long days = ChronoUnit.DAYS.between(today, last);
        if (days <= 0) return "Ends today";
        return days == 1 ? "1 day left" : days + " days left";
    }

    /** "7-day challenge". */
    public static String challengeLength(int days) {
        return days == 1 ? "1-day challenge" : days + "-day challenge";
    }

    private static String orElse(String v, String fallback) {
        return v == null || v.isEmpty() ? fallback : v;
    }
}
