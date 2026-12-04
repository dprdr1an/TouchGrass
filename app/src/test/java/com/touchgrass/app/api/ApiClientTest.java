package com.touchgrass.app.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.touchgrass.app.model.AuthSession;
import com.touchgrass.app.session.SessionManager;
import com.touchgrass.app.testing.FakeTransport;
import com.touchgrass.app.testing.Fixtures;
import com.touchgrass.app.testing.InMemoryTokenStore;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public class ApiClientTest {

    private static final Instant NOW = Instant.parse("2026-03-02T02:00:00Z");
    private static final String BASE = "http://10.0.2.2:8080/";

    private InMemoryTokenStore store;
    private SessionManager session;
    private AtomicInteger expiredCalls;

    @Before
    public void setUp() {
        store = new InMemoryTokenStore();
        session = new SessionManager(store, Clock.fixed(NOW, ZoneOffset.UTC));
        expiredCalls = new AtomicInteger();
        session.setListener(expiredCalls::incrementAndGet);
    }

    private static String tokens(String access, String refresh) {
        try {
            return "{\"user\":" + Fixtures.json("auth_register").getJSONObject("user") + ",\"tokens\":{\"tokenType\":\"Bearer\","
                    + "\"accessToken\":\"" + access + "\",\"accessTokenExpiresAt\":\"2026-03-02T02:15:00.000Z\","
                    + "\"refreshToken\":\"" + refresh + "\",\"refreshTokenExpiresAt\":\"2026-04-01T02:00:00.000Z\"}}";
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    private void signIn(String access, String refresh) {
        session.start(new AuthSession(access, NOW.plusSeconds(900), refresh));
    }

    @Test
    public void sendsBearerTokenAndJson() throws Exception {
        signIn("access-1", "refresh-1");
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(200, Fixtures.text("me")));
        ApiClient api = new ApiClient(BASE, t, session);

        api.get("api/v1/me", ApiClient.Auth.REQUIRED);

        HttpTransport.Request r = t.requests.get(0);
        assertEquals("GET", r.method);
        assertEquals(BASE + "api/v1/me", r.url);
        assertEquals("Bearer access-1", r.headers.get("Authorization"));
        assertEquals("application/json", r.headers.get("Accept"));
    }

    @Test
    public void optionalAuth_sendsNoHeaderWhenSignedOut() throws Exception {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(200, Fixtures.text("quests_list")));
        new ApiClient(BASE, t, session).get("api/v1/quests", ApiClient.Auth.OPTIONAL);
        assertNull(t.requests.get(0).headers.get("Authorization"));
    }

    @Test
    public void on401_refreshesOnceAndRetries() throws Exception {
        signIn("stale", "refresh-1");
        FakeTransport t = new FakeTransport(r -> {
            if (r.url.endsWith("auth/refresh")) return FakeTransport.json(200, tokens("fresh", "refresh-2"));
            String auth = r.headers.get("Authorization");
            return "Bearer fresh".equals(auth) ? FakeTransport.json(200, Fixtures.text("me"))
                    : FakeTransport.json(401, Fixtures.text("error_unauthorized"));
        });
        ApiClient api = new ApiClient(BASE, t, session);

        JSONObject me = api.get("api/v1/me", ApiClient.Auth.REQUIRED);

        assertEquals("Alex", me.getString("firstName"));
        assertEquals(1, t.count("POST", "auth/refresh"));
        assertTrue(t.requests.get(1).body.contains("refresh-1"));
        assertEquals("refresh-2", store.token); // rotated token persisted
        assertEquals(0, expiredCalls.get());
    }

    @Test
    public void concurrent401s_shareASingleRefresh() throws Exception {
        signIn("stale", "refresh-1");
        AtomicInteger refreshes = new AtomicInteger();
        FakeTransport t = new FakeTransport(r -> {
            if (r.url.endsWith("auth/refresh")) {
                refreshes.incrementAndGet();
                sleep(50);
                return FakeTransport.json(200, tokens("fresh", "refresh-2"));
            }
            return "Bearer fresh".equals(r.headers.get("Authorization"))
                    ? FakeTransport.json(200, Fixtures.text("me"))
                    : FakeTransport.json(401, Fixtures.text("error_unauthorized"));
        });
        ApiClient api = new ApiClient(BASE, t, session);

        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        List<Throwable> errors = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            new Thread(() -> {
                try {
                    start.await();
                    api.get("api/v1/me", ApiClient.Auth.REQUIRED);
                } catch (Throwable e) {
                    synchronized (errors) { errors.add(e); }
                } finally {
                    done.countDown();
                }
            }).start();
        }
        start.countDown();
        done.await();

        assertTrue(errors.toString(), errors.isEmpty());
        assertEquals("exactly one refresh for all concurrent 401s", 1, refreshes.get());
    }

    @Test
    public void rejectedRefresh_endsSessionAndNotifiesOnce() {
        signIn("stale", "revoked");
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(401, Fixtures.text("error_unauthorized")));
        ApiClient api = new ApiClient(BASE, t, session);
        try {
            api.get("api/v1/me", ApiClient.Auth.REQUIRED);
            fail("expected 401");
        } catch (ApiException e) {
            assertTrue(e.isUnauthorized());
        }
        assertNull(store.token);
        assertFalse(session.hasSession());
        assertEquals(1, expiredCalls.get());
    }

    @Test
    public void networkFailure_keepsSession() {
        signIn("access-1", "refresh-1");
        FakeTransport t = new FakeTransport(r -> { throw new IOException("offline"); });
        try {
            new ApiClient(BASE, t, session).get("api/v1/me", ApiClient.Auth.REQUIRED);
            fail("expected network error");
        } catch (ApiException e) {
            assertTrue(e.isNetworkError());
            assertEquals(0, e.getStatus());
        }
        assertTrue(session.hasSession());
        assertEquals(0, expiredCalls.get());
    }

    @Test
    public void expiredAccessToken_isRefreshedBeforeTheCall() throws Exception {
        session.start(new AuthSession("old", NOW.plusSeconds(10), "refresh-1")); // inside the 30 s margin
        FakeTransport t = new FakeTransport(r -> r.url.endsWith("auth/refresh")
                ? FakeTransport.json(200, tokens("fresh", "refresh-2"))
                : FakeTransport.json(200, Fixtures.text("me")));
        new ApiClient(BASE, t, session).get("api/v1/me", ApiClient.Auth.REQUIRED);
        assertEquals("POST", t.requests.get(0).method);
        assertEquals("Bearer fresh", t.requests.get(1).headers.get("Authorization"));
    }

    @Test
    public void errorEnvelope_mapsCodeMessageFieldsAndRequestId() {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(400, Fixtures.text("error_validation")));
        try {
            new ApiClient(BASE, t, session).post("api/v1/auth/register", new JSONObject(), ApiClient.Auth.NONE);
            fail("expected 400");
        } catch (ApiException e) {
            assertEquals(400, e.getStatus());
            assertEquals("VALIDATION_ERROR", e.getCode());
            assertTrue(e.getFieldErrors().containsKey("email"));
            assertFalse(e.getRequestId().isEmpty());
        }
    }

    @Test
    public void nonJsonErrorBody_isHandled() {
        FakeTransport t = new FakeTransport(r -> FakeTransport.json(502, "<html>Bad gateway</html>"));
        try {
            new ApiClient(BASE, t, session).get("api/v1/quests", ApiClient.Auth.NONE);
            fail();
        } catch (ApiException e) {
            assertTrue(e.isServerError());
        }
    }

    @Test
    public void withQuery_encodesValuesAndSkipsNulls() {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("q", "park & café");
        q.put("category", null);
        q.put("pageSize", "50");
        assertEquals("api/v1/quests?q=park%20%26%20caf%C3%A9&pageSize=50", ApiClient.withQuery("api/v1/quests", q));
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
