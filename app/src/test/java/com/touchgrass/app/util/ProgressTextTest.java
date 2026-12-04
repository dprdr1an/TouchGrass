package com.touchgrass.app.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.touchgrass.app.model.ActivityItem;
import com.touchgrass.app.model.Challenge;
import com.touchgrass.app.model.DayBucket;
import com.touchgrass.app.model.Place;

import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public class ProgressTextTest {

    private static final ZoneId MANILA = ZoneId.of("Asia/Manila");

    @Test
    public void duration_formatsMinutesAndHours() {
        assertEquals("0m", ProgressText.duration(0));
        assertEquals("45m", ProgressText.duration(45));
        assertEquals("1h", ProgressText.duration(60));
        assertEquals("4h 30m", ProgressText.duration(270));
    }

    @Test
    public void clock_formatsElapsedTimer() {
        assertEquals("0:00", ProgressText.clock(-5));
        assertEquals("1:05", ProgressText.clock(65));
        assertEquals("1:05:09", ProgressText.clock(3909));
    }

    @Test
    public void goalAndRemaining() {
        assertEquals("1h 30m of 2h goal", ProgressText.goal(90, 120));
        assertEquals("30m to go", ProgressText.remaining(90, 120));
        assertEquals("Goal reached", ProgressText.remaining(150, 120));
    }

    private static List<DayBucket> week(int... minutes) {
        List<DayBucket> days = new ArrayList<>();
        LocalDate monday = LocalDate.parse("2026-03-02");
        for (int i = 0; i < minutes.length; i++) days.add(new DayBucket(monday.plusDays(i), minutes[i], 0));
        return days;
    }

    @Test
    public void chartSummary_readsEveryDayAndTheBestOne() {
        String s = ProgressText.chartSummary(week(10, 0, 95, 0, 0, 30, 0));
        assertTrue(s, s.startsWith("Outdoor time by day: Mon 10m, Tue 0m, Wed 1h 35m"));
        assertTrue(s, s.endsWith("Most on Wed (1h 35m)."));
    }

    @Test
    public void chartSummary_emptyWeekSaysSo() {
        assertTrue(ProgressText.chartSummary(week(0, 0, 0, 0, 0, 0, 0)).endsWith("No outdoor time logged yet this week."));
        assertEquals("M", ProgressText.dayInitial(week(5).get(0)));
    }

    private static Challenge challenge(String status, String starts, String ends) {
        return new Challenge("c1", "T", "D", "hike", "quests_completed", "Complete 5 outdoor quests",
                Instant.parse(starts), Instant.parse(ends), 7, status, 3, null, null);
    }

    @Test
    public void challengeTiming_countsLocalDaysLeft() {
        Instant now = Instant.parse("2026-03-02T02:00:00Z"); // Mon 10:00 in Manila
        assertEquals("6 days left", ProgressText.challengeTiming(
                challenge("active", "2026-03-01T02:00:00Z", "2026-03-08T02:00:00Z"), now, MANILA));
        assertEquals("Ends today", ProgressText.challengeTiming(
                challenge("active", "2026-03-01T02:00:00Z", "2026-03-02T10:00:00Z"), now, MANILA));
        assertEquals("1 day left", ProgressText.challengeTiming(
                challenge("active", "2026-03-01T02:00:00Z", "2026-03-03T10:00:00Z"), now, MANILA));
        // Ends exactly at local midnight Tue: the last full day is Monday (today).
        assertEquals("Ends today", ProgressText.challengeTiming(
                challenge("active", "2026-03-01T02:00:00Z", "2026-03-02T16:00:00Z"), now, MANILA));
        assertEquals("Starts Mon, Mar 9", ProgressText.challengeTiming(
                challenge("upcoming", "2026-03-09T02:00:00Z", "2026-03-23T02:00:00Z"), now, MANILA));
        assertEquals("Ended Sun, Mar 1", ProgressText.challengeTiming(
                challenge("ended", "2026-02-20T02:00:00Z", "2026-03-01T02:00:00Z"), now, MANILA));
    }

    @Test
    public void challengeProgress_usesTheMetricsUnits() {
        assertEquals("3 / 5", ProgressText.challengeProgress("quests_completed", 3, 5));
        assertEquals("1h 30m / 4h", ProgressText.challengeProgress("outdoor_minutes", 90, 240));
        assertEquals("1,250 / 2,000 XP", ProgressText.challengeProgress("xp_earned", 1250, 2000));
        assertEquals("1 joined", ProgressText.participants(1));
        assertEquals("7-day challenge", ProgressText.challengeLength(7));
    }

    @Test
    public void activityTitles() {
        Instant t = Instant.parse("2026-03-02T02:00:00Z");
        assertEquals("Logged 45m outside", ProgressText.activityTitle(new ActivityItem("1",
                ActivityItem.OUTDOOR_SESSION_FINISHED, 0, t, null, null, null, null, null, 45)));
        assertEquals("Self-reported", ProgressText.activityDetail(new ActivityItem("1",
                ActivityItem.OUTDOOR_SESSION_FINISHED, 0, t, null, null, null, null, null, 45)));
        assertEquals("Completed Park Walk", ProgressText.activityTitle(new ActivityItem("2",
                ActivityItem.QUEST_COMPLETED, 150, t, "q", "Park Walk")));
        assertEquals("+150 XP", ProgressText.activityDetail(new ActivityItem("2",
                ActivityItem.QUEST_COMPLETED, 150, t, "q", "Park Walk")));
        assertEquals("Joined Weekend Outside", ProgressText.activityTitle(new ActivityItem("3",
                ActivityItem.CHALLENGE_JOINED, 0, t, null, null, null, "Weekend Outside", null, null)));
        assertEquals("Reached level 2", ProgressText.activityTitle(new ActivityItem("4",
                ActivityItem.LEVEL_UP, 0, t, null, null, null, null, 2, null)));
    }

    @Test
    public void placeLinks_preferHttpsProviderLinkElseGeoUri() {
        assertEquals("https://maps.google.com/?cid=1",
                PlaceLinks.uriFor(new Place("p", "Park", null, 1, 2, "https://maps.google.com/?cid=1")));
        assertEquals("geo:14.600000,121.000000?q=14.600000,121.000000(Rizal%20Park)",
                PlaceLinks.uriFor(new Place("p", "Rizal Park", null, 14.6, 121, null)));
        assertTrue(PlaceLinks.uriFor(new Place("p", "X", null, 0, 0, "javascript:alert(1)")).startsWith("geo:"));
    }
}
