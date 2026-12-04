package com.touchgrass.app.repo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.touchgrass.app.api.ApiClient;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.model.AuthSession;
import com.touchgrass.app.session.SessionManager;
import com.touchgrass.app.testing.FakeTransport;
import com.touchgrass.app.testing.Fixtures;
import com.touchgrass.app.testing.InMemoryTokenStore;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

public class RemoteProgressChallengePlacesTest {

    private static final Instant NOW = Instant.parse("2026-03-02T02:00:00Z");
    private static final String BASE = "http://10.0.2.2:8080/";

    private ApiClient api(FakeTransport t) {
        SessionManager s = new SessionManager(new InMemoryTokenStore(), Clock.fixed(NOW, ZoneOffset.UTC));
        s.start(new AuthSession("access", NOW.plusSeconds(900), "refresh"));
        return new ApiClient(BASE, t, s);
    }

    @Test
    public void progress_weekAndSessionEndpoints() throws Exception {
        FakeTransport t = new FakeTransport(r -> {
            if (r.url.endsWith("/finish")) return FakeTransport.json(200, Fixtures.text("outdoor_session_finished"));
            if (r.method.equals("POST")) return FakeTransport.json(201, Fixtures.text("outdoor_session_started"));
            return FakeTransport.json(200, Fixtures.text("me_progress"));
        });
        RemoteProgressRepository repo = new RemoteProgressRepository(api(t));
        assertEquals(10, repo.week().getTotalMinutes());
        assertEquals(BASE + "api/v1/me/progress?period=week", t.requests.get(0).url);

        assertTrue(repo.startSession().isActive());
        assertEquals(BASE + "api/v1/me/outdoor-sessions", t.requests.get(1).url);
        assertEquals("{}", t.requests.get(1).body);

        assertEquals(Integer.valueOf(10), repo.finishSession("abc-1").getCreditedMinutes());
        assertEquals(BASE + "api/v1/me/outdoor-sessions/abc-1/finish", t.requests.get(2).url);
        assertEquals("Bearer access", t.requests.get(2).headers.get("Authorization"));
    }

    @Test
    public void challenges_listJoinLeave() throws Exception {
        FakeTransport t = new FakeTransport(r -> {
            if (r.method.equals("DELETE")) return FakeTransport.json(204, "");
            if (r.method.equals("POST")) return FakeTransport.json(201, Fixtures.text("challenge_join"));
            if (r.url.contains("/me/challenges")) return FakeTransport.json(200, Fixtures.text("me_challenges"));
            return FakeTransport.json(200, Fixtures.text("challenges_active"));
        });
        RemoteChallengeRepository repo = new RemoteChallengeRepository(api(t));
        assertFalse(repo.active().isEmpty());
        assertEquals(BASE + "api/v1/challenges?status=active", t.requests.get(0).url);
        assertEquals(1, repo.joined().size());
        assertTrue(repo.join("c 1").isJoined());
        assertEquals(BASE + "api/v1/challenges/c%201/join", t.requests.get(2).url);
        repo.leave("c1");
        assertEquals("DELETE", t.requests.get(3).method);
        assertEquals("{}", t.requests.get(3).body);
        assertEquals("application/json; charset=utf-8", t.requests.get(3).headers.get("Content-Type"));
        assertEquals(BASE + "api/v1/challenges/c1/join", t.requests.get(3).url);
    }

    @Test
    public void places_roundCoordinatesAndEncodeQuery() throws Exception {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(200, Fixtures.text("places_nearby")));
        RemotePlacesRepository repo = new RemotePlacesRepository(api(t));
        repo.nearby(14.599512345, 120.98421987, 5000);
        assertEquals(BASE + "api/v1/places/nearby?lat=14.5995&lng=120.9842&radius=5000", t.requests.get(0).url);
        repo.search("rizal park", null, null);
        assertEquals(BASE + "api/v1/places/search?q=rizal%20park", t.requests.get(1).url);
    }

    @Test
    public void places_areaSendsTheVisibleBoxRoundedAndAnOptionalName() throws Exception {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(200, Fixtures.text("places_area")));
        RemotePlacesRepository repo = new RemotePlacesRepository(api(t));
        com.touchgrass.app.model.PlacesResult r = repo.area(
                new com.touchgrass.app.model.MapArea(14.551234, 120.971234, 14.601234, 121.021234), null);
        assertEquals(BASE + "api/v1/places/area?south=14.5512&west=120.9712&north=14.6012&east=121.0212",
                t.requests.get(0).url);
        assertEquals("osm:way/1001", r.getItems().get(0).getId());
        repo.area(new com.touchgrass.app.model.MapArea(14.55, 120.97, 14.6, 121.02), "luneta park");
        assertEquals(BASE + "api/v1/places/area?south=14.5500&west=120.9700&north=14.6000&east=121.0200&q=luneta%20park",
                t.requests.get(1).url);
    }

    @Test
    public void places_statusAsksTheServer() throws Exception {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(200, Fixtures.text("places_status")));
        assertTrue(new RemotePlacesRepository(api(t)).status().isEnabled());
        assertEquals(BASE + "api/v1/places/status", t.requests.get(0).url);
        assertEquals("Bearer access", t.requests.get(0).headers.get("Authorization"));
    }

    @Test
    public void places_misconfiguredServerSurfacesItsCode() {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(503,
                "{\"error\":{\"code\":\"PLACES_MISCONFIGURED\",\"message\":\"setup needs attention\"},\"requestId\":\"r1\"}"));
        try {
            new RemotePlacesRepository(api(t)).nearby(1, 2, 3000);
            fail("expected ApiException");
        } catch (ApiException e) {
            assertEquals("PLACES_MISCONFIGURED", e.getCode());
        }
    }

    @Test
    public void places_disabledServerSurfacesItsCode() {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(503,
                "{\"error\":{\"code\":\"PLACES_DISABLED\",\"message\":\"Place search is not configured on this server.\"},\"requestId\":\"r1\"}"));
        try {
            new RemotePlacesRepository(api(t)).search("park", null, null);
            fail("expected ApiException");
        } catch (ApiException e) {
            assertEquals("PLACES_DISABLED", e.getCode());
            assertEquals(503, e.getStatus());
        }
    }
}
