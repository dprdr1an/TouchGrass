package com.touchgrass.app.session;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.touchgrass.app.model.AuthSession;
import com.touchgrass.app.testing.InMemoryTokenStore;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

public class SessionManagerTest {

    private static final Instant NOW = Instant.parse("2026-03-02T02:00:00Z");

    @Test
    public void restoresFromStoredRefreshToken_afterRestart() {
        InMemoryTokenStore store = new InMemoryTokenStore();
        store.token = "saved-refresh";
        SessionManager restored = new SessionManager(store, Clock.fixed(NOW, ZoneOffset.UTC));
        assertTrue(restored.hasSession());
        assertEquals("saved-refresh", restored.currentRefreshToken());
    }

    @Test
    public void persistsOnlyTheRefreshToken() {
        InMemoryTokenStore store = new InMemoryTokenStore();
        SessionManager s = new SessionManager(store, Clock.fixed(NOW, ZoneOffset.UTC));
        s.start(new AuthSession("access", NOW.plusSeconds(900), "refresh"));
        assertEquals("refresh", store.token);
    }

    @Test
    public void signOut_clearsWithoutTheExpiredCallback() {
        InMemoryTokenStore store = new InMemoryTokenStore();
        SessionManager s = new SessionManager(store, Clock.fixed(NOW, ZoneOffset.UTC));
        int[] expired = {0};
        s.setListener(() -> expired[0]++);
        s.start(new AuthSession("access", NOW.plusSeconds(900), "refresh"));
        s.signOut();
        assertFalse(s.hasSession());
        assertNull(store.token);
        assertEquals(0, expired[0]);
    }

    @Test
    public void validAccessToken_isReusedWithoutRefresh() throws Exception {
        SessionManager s = new SessionManager(new InMemoryTokenStore(), Clock.fixed(NOW, ZoneOffset.UTC));
        s.start(new AuthSession("access", NOW.plusSeconds(900), "refresh"));
        assertEquals("access", s.accessToken(rt -> { throw new AssertionError("should not refresh"); }));
    }

    @Test
    public void parallelExpiries_notifyOnlyOnce() {
        SessionManager s = new SessionManager(new InMemoryTokenStore(), Clock.fixed(NOW, ZoneOffset.UTC));
        int[] expired = {0};
        s.setListener(() -> expired[0]++);
        s.start(new AuthSession("access", NOW.plusSeconds(900), "refresh"));
        s.expire();
        s.expire();
        s.expire();
        assertEquals(1, expired[0]);
    }
}
