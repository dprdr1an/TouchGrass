package com.touchgrass.app.repo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.touchgrass.app.api.ApiClient;
import com.touchgrass.app.data.FilterState;
import com.touchgrass.app.model.AuthSession;
import com.touchgrass.app.session.SessionManager;
import com.touchgrass.app.testing.FakeTransport;
import com.touchgrass.app.testing.Fixtures;
import com.touchgrass.app.testing.InMemoryTokenStore;

import org.junit.Test;

import java.time.Clock;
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
    public void checkIn_postsToTheAssignmentWithoutAnyXp() throws Exception {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(200, Fixtures.text("check_in")));
        RemoteQuestRepository repo = new RemoteQuestRepository(new ApiClient(BASE, t, signedIn()));
        assertEquals(250, repo.checkIn("uq-1").getXpAwarded());
        assertEquals("POST", t.requests.get(0).method);
        assertEquals(BASE + "api/v1/me/quests/uq-1/check-in", t.requests.get(0).url);
        assertNull("the client never sends XP", t.requests.get(0).body);
    }

    @Test
    public void recommended_asksForFeaturedQuestsTheUserDoesntHold() throws Exception {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(200, Fixtures.text("quests_list")));
        new RemoteQuestRepository(new ApiClient(BASE, t, signedIn())).recommended(5);
        assertEquals(BASE + "api/v1/quests?featured=true&excludeActive=true&pageSize=5", t.requests.get(0).url);
        assertEquals("Bearer access", t.requests.get(0).headers.get("Authorization"));
    }
}
