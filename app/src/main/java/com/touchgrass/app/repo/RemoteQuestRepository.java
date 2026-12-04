package com.touchgrass.app.repo;

import com.touchgrass.app.api.ApiClient;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.api.JsonMapper;
import com.touchgrass.app.data.FilterState;
import com.touchgrass.app.model.CheckInResult;
import com.touchgrass.app.model.MyQuestsPage;
import com.touchgrass.app.model.Page;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.model.QuestDetail;
import com.touchgrass.app.model.UserQuest;

import org.json.JSONObject;

import java.util.LinkedHashMap;
import java.util.Map;

public final class RemoteQuestRepository implements QuestRepository {

    private final ApiClient api;

    public RemoteQuestRepository(ApiClient api) {
        this.api = api;
    }

    @Override
    public Page<Quest> search(FilterState filters, String query, int pageSize) throws ApiException {
        Map<String, String> params = filters.toQueryParams();
        String q = query == null ? "" : query.trim();
        if (!q.isEmpty()) params.put("q", q);
        params.put("pageSize", String.valueOf(pageSize));
        return JsonMapper.questPage(api.get(ApiClient.withQuery("api/v1/quests", params), ApiClient.Auth.OPTIONAL));
    }

    @Override
    public Page<Quest> recommended(int pageSize) throws ApiException {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("featured", "true");
        params.put("excludeActive", "true");
        params.put("pageSize", String.valueOf(pageSize));
        return JsonMapper.questPage(api.get(ApiClient.withQuery("api/v1/quests", params), ApiClient.Auth.OPTIONAL));
    }

    @Override
    public QuestDetail detail(String questId) throws ApiException {
        return JsonMapper.questDetail(api.get("api/v1/quests/" + questId, ApiClient.Auth.OPTIONAL));
    }

    @Override
    public MyQuestsPage myQuests(String status, int pageSize) throws ApiException {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("status", status);
        params.put("pageSize", String.valueOf(pageSize));
        return JsonMapper.myQuests(api.get(ApiClient.withQuery("api/v1/me/quests", params), ApiClient.Auth.REQUIRED));
    }

    @Override
    public UserQuest accept(String questId) throws ApiException {
        return JsonMapper.userQuestResponse(
                api.post("api/v1/me/quests", RemoteAuthRepository.json("questId", questId), ApiClient.Auth.REQUIRED));
    }

    @Override
    public CheckInResult checkIn(String userQuestId) throws ApiException {
        // Honor-based: check-in takes no input, so the body is the agreed empty object {}.
        return JsonMapper.checkIn(api.post("api/v1/me/quests/" + Paths.segment(userQuestId) + "/check-in",
                new JSONObject(), ApiClient.Auth.REQUIRED));
    }
}
