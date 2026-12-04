package com.touchgrass.app.model;

import java.time.Instant;

/** Token pair from register/login/refresh. Never logged or shown. */
public final class AuthSession {

    private final String accessToken;
    private final Instant accessTokenExpiresAt;
    private final String refreshToken;

    public AuthSession(String accessToken, Instant accessTokenExpiresAt, String refreshToken) {
        this.accessToken = accessToken;
        this.accessTokenExpiresAt = accessTokenExpiresAt;
        this.refreshToken = refreshToken;
    }

    public String getAccessToken() { return accessToken; }
    public Instant getAccessTokenExpiresAt() { return accessTokenExpiresAt; }
    public String getRefreshToken() { return refreshToken; }

    @Override
    public String toString() {
        return "AuthSession{expiresAt=" + accessTokenExpiresAt + ", tokens=[redacted]}";
    }
}
