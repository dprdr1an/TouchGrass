package com.touchgrass.app.api;

import com.touchgrass.app.model.Achievement;
import com.touchgrass.app.model.ActivityItem;
import com.touchgrass.app.model.AppNotification;
import com.touchgrass.app.model.AuthSession;
import com.touchgrass.app.model.CheckInResult;
import com.touchgrass.app.model.MyQuestsPage;
import com.touchgrass.app.model.NotificationsPage;
import com.touchgrass.app.model.Page;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.model.QuestDetail;
import com.touchgrass.app.model.UserProfile;
import com.touchgrass.app.model.UserQuest;
import com.touchgrass.app.model.UserStats;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Maps API JSON (the wire DTOs documented in backend/openapi.json) to immutable app models.
 * Views only ever see the models. A response that doesn't match the contract becomes an
 * INVALID_RESPONSE ApiException instead of a crash.
 */
public final class JsonMapper {

    private JsonMapper() { }

    /** Wraps a mapping step so contract mismatches surface as ApiException. */
    interface Mapping<T> {
        T map() throws JSONException;
    }

    static <T> T safely(Mapping<T> mapping) throws ApiException {
        try {
            return mapping.map();
        } catch (JSONException | DateTimeParseException | NullPointerException e) {
            ApiException ex = new ApiException(200, ApiException.INVALID_RESPONSE, "Unexpected response from server.", null, null);
            ex.initCause(e);
            throw ex;
        }
    }

    // ----- helpers -----

    private static String str(JSONObject o, String key) throws JSONException {
        return o.getString(key);
    }

    private static String strOrNull(JSONObject o, String key) {
        return o.isNull(key) ? null : o.optString(key, null);
    }

    private static Integer intOrNull(JSONObject o, String key) throws JSONException {
        return o.isNull(key) ? null : o.getInt(key);
    }

    private static Instant instant(JSONObject o, String key) throws JSONException {
        return Instant.parse(o.getString(key));
    }

    private static Instant instantOrNull(JSONObject o, String key) {
        String v = strOrNull(o, key);
        return v == null ? null : Instant.parse(v);
    }

    // ----- auth & profile -----

    public static AuthSession authSession(JSONObject root) throws ApiException {
        return safely(() -> {
            JSONObject t = root.getJSONObject("tokens");
            return new AuthSession(str(t, "accessToken"), instant(t, "accessTokenExpiresAt"), str(t, "refreshToken"));
        });
    }

    /** The `user` object of an auth response (no stats). */
    public static UserProfile authUser(JSONObject root) throws ApiException {
        return safely(() -> user(root.getJSONObject("user"), null));
    }

    public static UserProfile profile(JSONObject root) throws ApiException {
        return safely(() -> user(root, stats(root.getJSONObject("stats"))));
    }

    private static UserProfile user(JSONObject u, UserStats stats) throws JSONException {
        return new UserProfile(str(u, "id"), str(u, "email"), str(u, "firstName"), strOrNull(u, "lastName"),
                str(u, "timezone"), instant(u, "createdAt"), stats);
    }

    static UserStats stats(JSONObject s) throws JSONException {
        return new UserStats(s.getInt("totalXp"), s.getInt("level"), str(s, "levelTitle"), s.getInt("xpIntoLevel"),
                s.getInt("xpPerLevel"), s.getInt("streakDays"), s.getInt("questsCompleted"), s.getInt("offlineHours"));
    }

    // ----- quests -----

    static Quest quest(JSONObject q) throws JSONException {
        return new Quest(str(q, "id"), str(q, "slug"), str(q, "title"), str(q, "description"), str(q, "category"),
                str(q, "difficulty"), q.getInt("xpReward"), q.getInt("durationMinutes"), str(q, "distanceLabel"),
                str(q, "locationLabel"), q.getBoolean("isAtHome"), q.getBoolean("isGroup"),
                strOrNull(q, "availabilityLabel"), intOrNull(q, "completionWindowHours"), str(q, "tip"),
                str(q, "imageKey"), q.getBoolean("featured"), "active".equals(strOrNull(q, "myStatus")));
    }

    public static Page<Quest> questPage(JSONObject root) throws ApiException {
        return safely(() -> {
            JSONArray items = root.getJSONArray("items");
            List<Quest> quests = new ArrayList<>(items.length());
            for (int i = 0; i < items.length(); i++) quests.add(quest(items.getJSONObject(i)));
            return new Page<>(quests, root.getInt("page"), root.getInt("pageSize"), root.getInt("total"));
        });
    }

    public static QuestDetail questDetail(JSONObject root) throws ApiException {
        return safely(() -> {
            JSONArray stepsJson = root.getJSONArray("steps");
            List<String> steps = new ArrayList<>(stepsJson.length());
            for (int i = 0; i < stepsJson.length(); i++) steps.add(stepsJson.getString(i));
            JSONObject a = root.optJSONObject("myAssignment");
            return new QuestDetail(quest(root.getJSONObject("quest")), Collections.unmodifiableList(steps),
                    a == null ? null : str(a, "id"), a == null ? null : instant(a, "dueAt"));
        });
    }

    static UserQuest userQuest(JSONObject u) throws JSONException {
        return new UserQuest(str(u, "id"), str(u, "status"), instant(u, "acceptedAt"), instant(u, "dueAt"),
                instantOrNull(u, "completedAt"), instantOrNull(u, "expiredAt"), intOrNull(u, "xpAwarded"),
                quest(u.getJSONObject("quest")));
    }

    public static UserQuest userQuestResponse(JSONObject root) throws ApiException {
        return safely(() -> userQuest(root));
    }

    public static MyQuestsPage myQuests(JSONObject root) throws ApiException {
        return safely(() -> {
            JSONArray items = root.getJSONArray("items");
            List<UserQuest> list = new ArrayList<>(items.length());
            for (int i = 0; i < items.length(); i++) list.add(userQuest(items.getJSONObject(i)));
            JSONObject c = root.getJSONObject("counts");
            return new MyQuestsPage(list, c.getInt("active"), c.getInt("completed"), c.getInt("expired"));
        });
    }

    public static CheckInResult checkIn(JSONObject root) throws ApiException {
        return safely(() -> {
            JSONArray unlocked = root.getJSONArray("unlockedAchievements");
            List<String> names = new ArrayList<>(unlocked.length());
            for (int i = 0; i < unlocked.length(); i++) names.add(unlocked.getJSONObject(i).getString("name"));
            return new CheckInResult(userQuest(root.getJSONObject("userQuest")), root.getBoolean("replayed"),
                    root.getInt("xpAwarded"), root.getBoolean("leveledUp"), names, stats(root.getJSONObject("stats")));
        });
    }

    // ----- achievements, notifications, activity -----

    public static List<Achievement> achievements(JSONObject root) throws ApiException {
        return safely(() -> {
            JSONArray items = root.getJSONArray("items");
            List<Achievement> list = new ArrayList<>(items.length());
            for (int i = 0; i < items.length(); i++) {
                JSONObject a = items.getJSONObject(i);
                list.add(new Achievement(str(a, "id"), str(a, "slug"), str(a, "name"), str(a, "description"),
                        str(a, "iconKey"), instantOrNull(a, "unlockedAt")));
            }
            return list;
        });
    }

    public static NotificationsPage notifications(JSONObject root) throws ApiException {
        return safely(() -> {
            JSONArray items = root.getJSONArray("items");
            List<AppNotification> list = new ArrayList<>(items.length());
            for (int i = 0; i < items.length(); i++) {
                JSONObject n = items.getJSONObject(i);
                list.add(new AppNotification(str(n, "id"), str(n, "type"), str(n, "title"), str(n, "body"),
                        strOrNull(n, "targetType"), strOrNull(n, "targetId"), n.getBoolean("read"), instant(n, "createdAt")));
            }
            return new NotificationsPage(list, root.getInt("total"), root.getInt("unreadCount"));
        });
    }

    public static int unreadCount(JSONObject root) throws ApiException {
        return safely(() -> root.getInt("unreadCount"));
    }

    public static List<ActivityItem> activity(JSONObject root) throws ApiException {
        return safely(() -> {
            JSONArray items = root.getJSONArray("items");
            List<ActivityItem> list = new ArrayList<>(items.length());
            for (int i = 0; i < items.length(); i++) {
                JSONObject a = items.getJSONObject(i);
                JSONObject q = a.optJSONObject("quest");
                list.add(new ActivityItem(str(a, "id"), str(a, "type"), a.getInt("xpDelta"), instant(a, "createdAt"),
                        q == null ? null : str(q, "id"), q == null ? null : str(q, "title")));
            }
            return list;
        });
    }
}
