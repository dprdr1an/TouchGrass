package com.touchgrass.app.repo;

import com.touchgrass.app.api.ApiClient;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.api.JsonMapper;
import com.touchgrass.app.model.OutdoorSession;
import com.touchgrass.app.model.WeeklyProgress;

import org.json.JSONObject;

public final class RemoteProgressRepository implements ProgressRepository {

    private final ApiClient api;

    public RemoteProgressRepository(ApiClient api) {
        this.api = api;
    }

    @Override
    public WeeklyProgress week() throws ApiException {
        return JsonMapper.weeklyProgress(api.get("api/v1/me/progress?period=week", ApiClient.Auth.REQUIRED));
    }

    @Override
    public OutdoorSession startSession() throws ApiException {
        return JsonMapper.outdoorSession(api.post("api/v1/me/outdoor-sessions", new JSONObject(), ApiClient.Auth.REQUIRED));
    }

    @Override
    public OutdoorSession finishSession(String sessionId) throws ApiException {
        return JsonMapper.outdoorSession(api.post("api/v1/me/outdoor-sessions/" + Paths.segment(sessionId) + "/finish",
                new JSONObject(), ApiClient.Auth.REQUIRED));
    }
}
