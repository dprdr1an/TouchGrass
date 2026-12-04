package com.touchgrass.app.repo;

import com.touchgrass.app.api.ApiClient;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.api.JsonMapper;
import com.touchgrass.app.model.Challenge;

import org.json.JSONObject;

import java.util.List;

public final class RemoteChallengeRepository implements ChallengeRepository {

    private final ApiClient api;

    public RemoteChallengeRepository(ApiClient api) {
        this.api = api;
    }

    @Override
    public List<Challenge> active() throws ApiException {
        return JsonMapper.challenges(api.get("api/v1/challenges?status=active", ApiClient.Auth.OPTIONAL));
    }

    @Override
    public List<Challenge> joined() throws ApiException {
        return JsonMapper.challenges(api.get("api/v1/me/challenges", ApiClient.Auth.REQUIRED));
    }

    @Override
    public Challenge detail(String challengeId) throws ApiException {
        return JsonMapper.challengeResponse(api.get("api/v1/challenges/" + Paths.segment(challengeId), ApiClient.Auth.OPTIONAL));
    }

    @Override
    public Challenge join(String challengeId) throws ApiException {
        return JsonMapper.challengeResponse(api.post("api/v1/challenges/" + Paths.segment(challengeId) + "/join",
                new JSONObject(), ApiClient.Auth.REQUIRED));
    }

    @Override
    public void leave(String challengeId) throws ApiException {
        api.delete("api/v1/challenges/" + Paths.segment(challengeId) + "/join", new JSONObject(), ApiClient.Auth.REQUIRED);
    }
}
