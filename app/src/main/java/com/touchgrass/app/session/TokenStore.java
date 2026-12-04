package com.touchgrass.app.session;

/** Durable storage for the refresh token only. Access tokens never touch disk. */
public interface TokenStore {
    /** The stored refresh token, or null. */
    String loadRefreshToken();

    void saveRefreshToken(String refreshToken);

    void clear();
}
