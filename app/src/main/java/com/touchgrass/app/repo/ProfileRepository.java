package com.touchgrass.app.repo;

import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.model.Achievement;
import com.touchgrass.app.model.ActivityItem;
import com.touchgrass.app.model.NotificationsPage;
import com.touchgrass.app.model.UserProfile;

import java.util.List;

/** Profile, badges, notifications and activity. Blocking: call from a background task. */
public interface ProfileRepository {

    UserProfile profile() throws ApiException;

    List<Achievement> achievements() throws ApiException;

    List<ActivityItem> recentActivity(int pageSize) throws ApiException;

    NotificationsPage notifications(int pageSize) throws ApiException;

    int unreadNotificationCount() throws ApiException;

    /** Marks the given notifications read, or all of them when ids is null. Returns the unread count. */
    int markNotificationsRead(List<String> ids) throws ApiException;
}
