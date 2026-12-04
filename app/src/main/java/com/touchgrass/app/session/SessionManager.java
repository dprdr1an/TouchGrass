package com.touchgrass.app.session;

import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.model.AuthSession;

import java.time.Clock;
import java.time.Instant;

/**
 * Owns the session. The access token is kept in memory only; the refresh token goes through
 * {@link TokenStore}. All methods are synchronized, so concurrent requests that find the
 * access token expired or rejected trigger exactly one refresh: later callers reuse its result.
 */
public final class SessionManager {

    /** Performs POST /auth/refresh. Implemented by the API client. */
    public interface Refresher {
        AuthSession refresh(String refreshToken) throws ApiException;
    }

    /** Called when the server rejects the session and the user must sign in again. */
    public interface Listener {
        void onSessionExpired();
    }

    /** Refresh this long before the access token's stated expiry. */
    private static final long EXPIRY_MARGIN_SECONDS = 30;

    private final TokenStore store;
    private final Clock clock;
    private Listener listener;

    private String accessToken;
    private Instant accessTokenExpiresAt;
    private String refreshToken;
    private boolean refreshTokenLoaded;

    public SessionManager(TokenStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    public synchronized void setListener(Listener listener) {
        this.listener = listener;
    }

    /** True if a session can be restored (a refresh token is stored). */
    public synchronized boolean hasSession() {
        return currentRefreshToken() != null;
    }

    public synchronized void start(AuthSession session) {
        accessToken = session.getAccessToken();
        accessTokenExpiresAt = session.getAccessTokenExpiresAt();
        refreshToken = session.getRefreshToken();
        refreshTokenLoaded = true;
        store.saveRefreshToken(refreshToken);
    }

    public synchronized String currentRefreshToken() {
        if (!refreshTokenLoaded) {
            refreshToken = store.loadRefreshToken();
            refreshTokenLoaded = true;
        }
        return refreshToken;
    }

    /** A usable access token, refreshing first if it is missing or about to expire. */
    public synchronized String accessToken(Refresher refresher) throws ApiException {
        if (accessToken != null && accessTokenExpiresAt != null
                && clock.instant().plusSeconds(EXPIRY_MARGIN_SECONDS).isBefore(accessTokenExpiresAt)) {
            return accessToken;
        }
        return refresh(refresher);
    }

    /**
     * Called after the server answered 401 to `rejectedToken`. If another thread already
     * refreshed, its new token is returned without a second refresh.
     */
    public synchronized String refreshAfterRejection(String rejectedToken, Refresher refresher) throws ApiException {
        if (accessToken != null && !accessToken.equals(rejectedToken)) return accessToken;
        return refresh(refresher);
    }

    /** Local sign-out (after the server logout call, or if that call failed). No callback. */
    public synchronized void signOut() {
        clearState();
    }

    /**
     * The server rejected the session: clear it and tell the app to show sign-in. Only the
     * call that actually ends a live session notifies, so parallel failing requests produce
     * a single "please sign in again".
     */
    public void expire() {
        Listener l;
        synchronized (this) {
            boolean hadSession = accessToken != null || currentRefreshToken() != null;
            clearState();
            l = hadSession ? listener : null;
        }
        if (l != null) l.onSessionExpired();
    }

    private String refresh(Refresher refresher) throws ApiException {
        String rt = currentRefreshToken();
        if (rt == null) {
            expire();
            throw ApiException.unauthorized();
        }
        try {
            AuthSession next = refresher.refresh(rt);
            start(next);
            return next.getAccessToken();
        } catch (ApiException e) {
            // Only a definitive rejection ends the session; network errors keep it for a retry.
            if (e.isUnauthorized()) expire();
            throw e;
        }
    }

    private void clearState() {
        accessToken = null;
        accessTokenExpiresAt = null;
        refreshToken = null;
        refreshTokenLoaded = true;
        store.clear();
    }
}
