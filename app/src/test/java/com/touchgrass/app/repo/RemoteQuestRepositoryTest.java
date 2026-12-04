package com.touchgrass.app.repo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.touchgrass.app.api.ApiClient;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.api.HttpTransport;
import com.touchgrass.app.data.FilterState;
import com.touchgrass.app.model.AuthSession;
import com.touchgrass.app.model.CheckInResult;
import com.touchgrass.app.model.UserQuest;
import com.touchgrass.app.session.SessionManager;
import com.touchgrass.app.testing.FakeTransport;
import com.touchgrass.app.testing.Fixtures;
import com.touchgrass.app.testing.InMemoryTokenStore;

import org.junit.Test;

import java.time.Clock;
import java.util.Collections;
import java.time.Instant;
import java.time.ZoneOffset;

public class RemoteQuestRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-03-02T02:00:00Z");
    private static final String BASE = "http://10.0.2.2:8080/";

    private SessionManager signedIn() {
        SessionManager s = new SessionManager(new InMemoryTokenStore(), Clock.fixed(NOW, ZoneOffset.UTC));
        s.start(new AuthSession("access", NOW.plusSeconds(900), "refresh"));
        return s;
    }

    @Test
    public void search_sendsFiltersAndQueryToTheServer() throws Exception {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(200, Fixtures.text("quests_list")));
        RemoteQuestRepository repo = new RemoteQuestRepository(new ApiClient(BASE, t, signedIn()));
        assertEquals(7, repo.search(new FilterState(), " park ", 50).getTotal());
        assertEquals(BASE + "api/v1/quests?category=Outdoors&duration=under60&location=near&q=park&pageSize=50",
                t.requests.get(0).url);
    }

    @Test
    public void checkIn_postsAnEmptyJsonObjectWithJsonContentType() throws Exception {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(200, Fixtures.text("check_in")));
        RemoteQuestRepository repo = new RemoteQuestRepository(new ApiClient(BASE, t, signedIn()));
        repo.checkIn("997dc693-8f75-4075-8671-c988b9f6761d");
        HttpTransport.Request sent = t.requests.get(0);
        assertEquals("POST", sent.method);
        assertEquals(BASE + "api/v1/me/quests/997dc693-8f75-4075-8671-c988b9f6761d/check-in", sent.url);
        // The API contract: a {} JSON body. A bodyless POST gets labelled form-encoded by Android's
        // HttpURLConnection and the server answers 415 UNSUPPORTED_MEDIA_TYPE.
        assertEquals("application/json; charset=utf-8", sent.headers.get("Content-Type"));
        assertEquals("{}", sent.body);
        assertEquals("Bearer access", sent.headers.get("Authorization"));
        assertEquals("application/json", sent.headers.get("Accept"));
    }

    @Test
    public void checkIn_returnsWhatTheServerAwarded() throws Exception {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(200, Fixtures.text("check_in")));
        CheckInResult r = new RemoteQuestRepository(new ApiClient(BASE, t, signedIn())).checkIn("uq-1");
        assertEquals(250, r.getXpAwarded());
        assertFalse(r.isReplayed());
        assertEquals(UserQuest.COMPLETED, r.getUserQuest().getStatus());
        assertEquals("Golden Hour Walk", r.getQuestTitle());
        assertEquals(250, r.getStats().getTotalXp());
        assertEquals(Collections.singletonList("First Step"), r.getUnlockedAchievementNames());
    }

    @Test
    public void checkIn_aReplayedRetryReportsTheOriginalAwardWithoutANewOne() throws Exception {
        String replay = Fixtures.text("check_in").replace("\"replayed\": false", "\"replayed\": true")
                .replace("\"replayed\":false", "\"replayed\":true");
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(200, replay));
        CheckInResult r = new RemoteQuestRepository(new ApiClient(BASE, t, signedIn())).checkIn("uq-1");
        assertTrue(r.isReplayed());
        assertEquals(250, r.getXpAwarded());
    }

    @Test
    public void checkIn_failureIsAStructuredErrorAndNothingIsCompleted() {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(415,
                "{\"error\":{\"code\":\"UNSUPPORTED_MEDIA_TYPE\",\"message\":\"Send a JSON body with Content-Type: application/json.\"},\"requestId\":\"r1\"}"));
        try {
            new RemoteQuestRepository(new ApiClient(BASE, t, signedIn())).checkIn("uq-1");
            fail("expected an ApiException");
        } catch (ApiException e) {
            assertEquals(415, e.getStatus());
            assertTrue(e.is("UNSUPPORTED_MEDIA_TYPE"));
        }
        assertEquals("tried once; never retried on its own", 1, t.count("POST", "/check-in"));
    }

    @Test
    public void checkIn_expiredQuestComesBackAsItsOwnCode() {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(409,
                "{\"error\":{\"code\":\"QUEST_EXPIRED\",\"message\":\"This quest expired before it was checked in.\"}}"));
        try {
            new RemoteQuestRepository(new ApiClient(BASE, t, signedIn())).checkIn("uq-1");
            fail("expected an ApiException");
        } catch (ApiException e) {
            assertTrue(e.is("QUEST_EXPIRED"));
            assertEquals("This quest expired before it was checked in.", e.getMessage());
        }
    }

    @Test
    public void everyWriteCarriesJsonAndReadsCarryNoBody() {
        assertNull(ApiClient.requestBody("GET", null));
        assertEquals("{}", ApiClient.requestBody("POST", null));
        assertEquals("{}", ApiClient.requestBody("DELETE", null));
        assertEquals("{}", ApiClient.requestBody("PATCH", null));
    }

    @Test
    public void recommended_asksForFeaturedQuestsTheUserDoesntHold() throws Exception {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(200, Fixtures.text("quests_list")));
        new RemoteQuestRepository(new ApiClient(BASE, t, signedIn())).recommended(5);
        assertEquals(BASE + "api/v1/quests?featured=true&excludeActive=true&pageSize=5", t.requests.get(0).url);
        assertEquals("Bearer access", t.requests.get(0).headers.get("Authorization"));
    }
}
