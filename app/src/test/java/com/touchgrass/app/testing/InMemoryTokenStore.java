package com.touchgrass.app.testing;

import com.touchgrass.app.session.TokenStore;

public final class InMemoryTokenStore implements TokenStore {
    public String token;

    @Override public String loadRefreshToken() { return token; }
    @Override public void saveRefreshToken(String refreshToken) { token = refreshToken; }
    @Override public void clear() { token = null; }
}
