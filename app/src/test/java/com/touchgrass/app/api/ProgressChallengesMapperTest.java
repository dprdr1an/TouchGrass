package com.touchgrass.app.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.touchgrass.app.model.Achievement;
import com.touchgrass.app.model.ActivityItem;
import com.touchgrass.app.model.Challenge;
import com.touchgrass.app.model.OutdoorSession;
import com.touchgrass.app.model.PlacesResult;
import com.touchgrass.app.model.WeeklyProgress;
import com.touchgrass.app.testing.Fixtures;

import org.json.JSONObject;
import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Maps the real responses captured from the backend for progress, sessions, challenges, places. */
public class ProgressChallengesMapperTest {

    @Test
    public void weeklyProgress_mapsTotalsDaysBadgesAndJourney() throws Exception {
        WeeklyProgress p = JsonMapper.weeklyProgress(Fixtures.json("me_progress"));
        assertEquals(LocalDate.parse("2026-03-02"), p.getStart());
        assertEquals(LocalDate.parse("2026-03-08"), p.getEnd());
        assertTrue(p.isCurrentWeek());
        assertEquals(10, p.getTotalMinutes());
        assertEquals(120, p.getGoalMinutes());
        assertEquals(8, p.getGoalPercent());
        assertEquals(1, p.getSessionsCount());
        assertEquals(7, p.getDays().size());
        assertEquals(10, p.getDays().get(0).getOutdoorMinutes());
        assertEquals(1, p.getDays().get(0).getQuestsCompleted());

        OutdoorSession active = p.getActiveSession();
        assertNotNull(active);
        assertTrue(active.isActive());
        assertNull(active.getEndedAt());
        assertNull(active.getCreditedMinutes());

        Achievement first = p.getAchievements().get(0);
        assertTrue(first.isUnlocked());
        Achievement locked = p.getAchievements().get(1);
        assertFalse(locked.isUnlocked());
        assertTrue(locked.hasProgress());
        assertEquals(1, locked.getProgressCurrent());
        assertEquals(7, locked.getProgressTarget());

        ActivityItem session = p.getRecentActivity().get(0);
        assertEquals(ActivityItem.OUTDOOR_SESSION_FINISHED, session.getType());
        assertEquals(Integer.valueOf(10), session.getMinutes());
        // Events at the same instant are ordered by id, so look the badge event up by type.
        ActivityItem badge = null;
        for (ActivityItem a : p.getRecentActivity()) {
            if (ActivityItem.ACHIEVEMENT_UNLOCKED.equals(a.getType())) badge = a;
        }
        assertNotNull(badge);
        assertEquals("First Step", badge.getAchievementName());
    }

    @Test
    public void weeklyProgress_weekWithoutSessionsHasZerosNotMadeUpNumbers() throws Exception {
        // A past week (before any session) for the same user: badges are lifetime, time is not.
        WeeklyProgress p = JsonMapper.weeklyProgress(Fixtures.json("me_progress_empty"));
        assertFalse(p.isCurrentWeek());
        assertEquals(0, p.getTotalMinutes());
        assertEquals(0, p.getSessionsCount());
        assertNull(p.getActiveSession());
        for (int i = 0; i < p.getDays().size(); i++) assertEquals(0, p.getDays().get(i).getOutdoorMinutes());
    }

    @Test
    public void outdoorSessions_mapStartedFinishedAndLists() throws Exception {
        OutdoorSession started = JsonMapper.outdoorSession(Fixtures.json("outdoor_session_started"));
        assertTrue(started.isActive());
        OutdoorSession finished = JsonMapper.outdoorSession(Fixtures.json("outdoor_session_finished"));
        assertEquals(OutdoorSession.FINISHED, finished.getStatus());
        assertEquals(Integer.valueOf(10), finished.getCreditedMinutes());
        assertEquals(Instant.parse("2026-03-02T02:10:00Z"), finished.getEndedAt());
        assertFalse(finished.isCapped());
        assertEquals(2, JsonMapper.outdoorSessions(Fixtures.json("outdoor_sessions")).size());
    }

    @Test
    public void challenges_mapCountsMembershipAndProgress() throws Exception {
        List<Challenge> active = JsonMapper.challenges(Fixtures.json("challenges_active"));
        assertFalse(active.isEmpty());
        for (Challenge c : active) {
            assertEquals(Challenge.ACTIVE, c.getStatus());
            assertTrue(c.getParticipantsCount() >= 0);
        }

        Challenge joined = JsonMapper.challengeResponse(Fixtures.json("challenge_join"));
        assertEquals("Trail Explorer Challenge", joined.getTitle());
        assertEquals("Complete 5 outdoor quests", joined.getGoalLabel());
        assertEquals(7, joined.getDurationDays());
        assertEquals(1, joined.getParticipantsCount());
        assertTrue(joined.isJoined());
        assertEquals(0, joined.getProgress().current);
        assertEquals(5, joined.getProgress().target);
        assertFalse(joined.getProgress().completed);

        List<Challenge> mine = JsonMapper.challenges(Fixtures.json("me_challenges"));
        assertEquals(1, mine.size());
        assertTrue(mine.get(0).isJoined());
    }

    @Test
    public void challenge_notJoinedHasNoProgress() throws Exception {
        for (Challenge c : JsonMapper.challenges(Fixtures.json("challenges_active"))) {
            if (!c.isJoined()) assertNull(c.getProgress());
        }
    }

    @Test
    public void places_mapItemsAndAttribution() throws Exception {
        PlacesResult r = JsonMapper.places(Fixtures.json("places_nearby"));
        assertEquals("© OpenStreetMap contributors", r.getAttribution());
        assertEquals("https://www.openstreetmap.org/copyright", r.getAttributionUrl());
        assertEquals(1, r.getItems().size());
        assertEquals("Sample Park (fixture)", r.getItems().get(0).getName());
        assertEquals(14.6, r.getItems().get(0).getLat(), 1e-9);
        assertNull(r.getItems().get(0).getMapsUrl());
    }

    @Test
    public void placesStatus_mapsEnabledAndAttribution() throws Exception {
        com.touchgrass.app.model.PlacesStatus s = JsonMapper.placesStatus(Fixtures.json("places_status"));
        assertTrue(s.isEnabled());
        assertEquals("© OpenStreetMap contributors", s.getAttribution());
        assertEquals("https://www.openstreetmap.org/copyright", s.getAttributionUrl());
        assertTrue(s.requiresArea());
        assertEquals("fake", s.getProvider());
        assertFalse(JsonMapper.placesStatus(new JSONObject("{\"enabled\":false,\"provider\":\"none\",\"attribution\":\"\"}")).isEnabled());
        com.touchgrass.app.model.PlacesStatus off = JsonMapper.placesStatus(
                new JSONObject("{\"enabled\":false,\"provider\":\"none\",\"attribution\":\"\",\"reason\":\"disabled\"}"));
        assertFalse(off.isMisconfigured());
        com.touchgrass.app.model.PlacesStatus bad = JsonMapper.placesStatus(
                new JSONObject("{\"enabled\":false,\"provider\":\"google\",\"attribution\":\"\",\"reason\":\"misconfigured\"}"));
        assertTrue(bad.isMisconfigured());
        assertFalse(bad.isEnabled());
    }

    @Test
    public void placesArea_mapsOsmWaysWithCentresAndLinks() throws Exception {
        PlacesResult r = JsonMapper.places(Fixtures.json("places_area"));
        assertEquals(1, r.getItems().size());
        assertEquals("osm:way/1001", r.getItems().get(0).getId());
        assertEquals("Sample Garden (fixture)", r.getItems().get(0).getName());
        assertNull(r.getItems().get(0).getAddress());
        assertEquals(14.58, r.getItems().get(0).getLat(), 1e-9);
        assertEquals("https://www.openstreetmap.org/way/1001", r.getItems().get(0).getMapsUrl());
        assertEquals("© OpenStreetMap contributors", r.getAttribution());
    }

    @Test
    public void placesStatus_olderServersWithoutNewFieldsStillMap() throws Exception {
        com.touchgrass.app.model.PlacesStatus s = JsonMapper.placesStatus(
                new JSONObject("{\"enabled\":true,\"provider\":\"google\",\"attribution\":\"Google Maps\"}"));
        assertTrue(s.isEnabled());
        assertFalse(s.requiresArea());
        assertNull(s.getAttributionUrl());
        assertEquals("google", s.getProvider());
    }

    @Test(expected = ApiException.class)
    public void weeklyProgress_contractMismatchIsAnApiException() throws Exception {
        JsonMapper.weeklyProgress(new JSONObject("{\"period\":\"week\"}"));
    }
}
