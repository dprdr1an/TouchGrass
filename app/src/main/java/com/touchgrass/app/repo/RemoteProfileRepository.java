package com.touchgrass.app.repo;

import com.touchgrass.app.api.ApiClient;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.api.JsonMapper;
import com.touchgrass.app.model.Achievement;
import com.touchgrass.app.model.ActivityItem;
import com.touchgrass.app.model.NotificationsPage;
import com.touchgrass.app.model.UserProfile;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

public final class RemoteProfileRepository implements ProfileRepository {

    private final ApiClient api;

    public RemoteProfileRepository(ApiClient api) {
        this.api = api;
    }

    @Override
    public UserProfile profile() throws ApiException {
        return JsonMapper.profile(api.get("api/v1/me", ApiClient.Auth.REQUIRED));
    }

    @Override
    public List<Achievement> achievements() throws ApiException {
        return JsonMapper.achievements(api.get("api/v1/me/achievements", ApiClient.Auth.REQUIRED));
    }

    @Override
    public List<ActivityItem> recentActivity(int pageSize) throws ApiException {
        return JsonMapper.activity(api.get("api/v1/me/activity?pageSize=" + pageSize, ApiClient.Auth.REQUIRED));
    }

    @Override
    public NotificationsPage notifications(int pageSize) throws ApiException {
        return JsonMapper.notifications(api.get("api/v1/me/notifications?pageSize=" + pageSize, ApiClient.Auth.REQUIRED));
    }

    @Override
    public int unreadNotificationCount() throws ApiException {
        return JsonMapper.unreadCount(api.get("api/v1/me/notifications?pageSize=1", ApiClient.Auth.REQUIRED));
    }

    @Override
    public int markNotificationsRead(List<String> ids) throws ApiException {
        JSONObject body = new JSONObject();
        if (ids != null) {
            try {
                body.put("ids", new JSONArray(ids));
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
        }
        return JsonMapper.unreadCount(api.patch("api/v1/me/notifications/read", body, ApiClient.Auth.REQUIRED));
    }
}
