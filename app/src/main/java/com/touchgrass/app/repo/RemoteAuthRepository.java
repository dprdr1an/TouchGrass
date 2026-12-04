package com.touchgrass.app.repo;

import com.touchgrass.app.api.ApiClient;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.api.JsonMapper;
import com.touchgrass.app.model.UserProfile;
import com.touchgrass.app.session.SessionManager;

import org.json.JSONException;
import org.json.JSONObject;

public final class RemoteAuthRepository implements AuthRepository {

    private final ApiClient api;
    private final SessionManager session;

    public RemoteAuthRepository(ApiClient api, SessionManager session) {
        this.api = api;
        this.session = session;
    }

    @Override
    public UserProfile register(String firstName, String email, String password, String timezone) throws ApiException {
        JSONObject body = json("firstName", firstName, "email", email, "password", password, "timezone", timezone);
        return startSession(api.post("api/v1/auth/register", body, ApiClient.Auth.NONE));
    }

    @Override
    public UserProfile login(String email, String password) throws ApiException {
        JSONObject body = json("email", email, "password", password);
        return startSession(api.post("api/v1/auth/login", body, ApiClient.Auth.NONE));
    }

    private UserProfile startSession(JSONObject response) throws ApiException {
        UserProfile user = JsonMapper.authUser(response);
        session.start(JsonMapper.authSession(response));
        return user;
    }

    @Override
    public void logout() {
        String refreshToken = session.currentRefreshToken();
        try {
            if (refreshToken != null) {
                api.post("api/v1/auth/logout", json("refreshToken", refreshToken), ApiClient.Auth.REQUIRED);
            }
        } catch (ApiException ignored) {
            // Offline or already invalid: the local session is cleared regardless.
        } finally {
            session.signOut();
        }
    }

    @Override
    public void deleteAccount(String password) throws ApiException {
        api.delete("api/v1/me", json("password", password), ApiClient.Auth.REQUIRED);
        session.signOut();
    }

    @Override
    public boolean hasSession() {
        return session.hasSession();
    }

    static JSONObject json(String... keyValues) {
        JSONObject o = new JSONObject();
        try {
            for (int i = 0; i < keyValues.length; i += 2) o.put(keyValues[i], keyValues[i + 1]);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return o;
    }
}
