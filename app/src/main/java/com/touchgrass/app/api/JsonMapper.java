package com.touchgrass.app.api;

import com.touchgrass.app.model.Achievement;
import com.touchgrass.app.model.ActivityItem;
import com.touchgrass.app.model.AppNotification;
import com.touchgrass.app.model.AuthSession;
import com.touchgrass.app.model.Challenge;
import com.touchgrass.app.model.CheckInResult;
import com.touchgrass.app.model.DayBucket;
import com.touchgrass.app.model.MyQuestsPage;
import com.touchgrass.app.model.NotificationsPage;
import com.touchgrass.app.model.OutdoorSession;
import com.touchgrass.app.model.Page;
import com.touchgrass.app.model.Place;
import com.touchgrass.app.model.PlacesResult;
import com.touchgrass.app.model.PlacesStatus;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.model.QuestDetail;
import com.touchgrass.app.model.UserProfile;
import com.touchgrass.app.model.UserQuest;
import com.touchgrass.app.model.UserStats;
import com.touchgrass.app.model.WeeklyProgress;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.Instant;
import java.time.LocalDate;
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
            for (int i = 0; i < items.length(); i++) list.add(achievement(items.getJSONObject(i)));
            return list;
        });
    }

    static Achievement achievement(JSONObject a) throws JSONException {
        JSONObject p = a.optJSONObject("progress");
        return new Achievement(str(a, "id"), str(a, "slug"), str(a, "name"), str(a, "description"),
                str(a, "iconKey"), instantOrNull(a, "unlockedAt"),
                p == null ? -1 : p.getInt("current"), p == null ? -1 : p.getInt("target"));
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
        return safely(() -> activityList(root.getJSONArray("items")));
    }

    static List<ActivityItem> activityList(JSONArray items) throws JSONException {
        List<ActivityItem> list = new ArrayList<>(items.length());
        for (int i = 0; i < items.length(); i++) {
            JSONObject a = items.getJSONObject(i);
            JSONObject q = a.optJSONObject("quest");
            JSONObject ach = a.optJSONObject("achievement");
            JSONObject ch = a.optJSONObject("challenge");
            list.add(new ActivityItem(str(a, "id"), str(a, "type"), a.getInt("xpDelta"), instant(a, "createdAt"),
                    q == null ? null : str(q, "id"), q == null ? null : str(q, "title"),
                    ach == null ? null : str(ach, "name"), ch == null ? null : str(ch, "title"),
                    a.has("level") ? intOrNull(a, "level") : null, a.has("minutes") ? intOrNull(a, "minutes") : null));
        }
        return list;
    }

    // ----- progress & outdoor sessions -----

    static OutdoorSession session(JSONObject s) throws JSONException {
        return new OutdoorSession(str(s, "id"), str(s, "status"), instant(s, "startedAt"), instantOrNull(s, "endedAt"),
                intOrNull(s, "creditedMinutes"), s.optBoolean("capped", false));
    }

    public static OutdoorSession outdoorSession(JSONObject root) throws ApiException {
        return safely(() -> session(root));
    }

    public static WeeklyProgress weeklyProgress(JSONObject root) throws ApiException {
        return safely(() -> {
            JSONObject o = root.getJSONObject("outdoor");
            JSONObject active = o.optJSONObject("activeSession");
            JSONArray daysJson = root.getJSONArray("days");
            List<DayBucket> days = new ArrayList<>(daysJson.length());
            for (int i = 0; i < daysJson.length(); i++) {
                JSONObject d = daysJson.getJSONObject(i);
                days.add(new DayBucket(LocalDate.parse(str(d, "date")), d.getInt("outdoorMinutes"), d.getInt("questsCompleted")));
            }
            JSONArray achJson = root.getJSONArray("achievements");
            List<Achievement> achievements = new ArrayList<>(achJson.length());
            for (int i = 0; i < achJson.length(); i++) achievements.add(achievement(achJson.getJSONObject(i)));
            return new WeeklyProgress(LocalDate.parse(str(root, "start")), LocalDate.parse(str(root, "end")),
                    root.getBoolean("isCurrentWeek"), o.getInt("totalMinutes"), o.getInt("goalMinutes"),
                    o.getInt("goalPercent"), o.getInt("sessionsCount"), active == null ? null : session(active),
                    Collections.unmodifiableList(days), Collections.unmodifiableList(achievements),
                    Collections.unmodifiableList(activityList(root.getJSONArray("recentActivity"))));
        });
    }

    public static List<OutdoorSession> outdoorSessions(JSONObject root) throws ApiException {
        return safely(() -> {
            JSONArray items = root.getJSONArray("items");
            List<OutdoorSession> list = new ArrayList<>(items.length());
            for (int i = 0; i < items.length(); i++) list.add(session(items.getJSONObject(i)));
            return list;
        });
    }

    // ----- challenges -----

    static Challenge challenge(JSONObject c) throws JSONException {
        JSONObject m = c.optJSONObject("membership");
        JSONObject p = c.optJSONObject("progress");
        return new Challenge(str(c, "id"), str(c, "title"), str(c, "description"), str(c, "imageKey"), str(c, "metric"),
                str(c, "goalLabel"), instant(c, "startsAt"), instant(c, "endsAt"), c.getInt("durationDays"),
                str(c, "status"), c.getInt("participantsCount"), m == null ? null : instant(m, "joinedAt"),
                p == null ? null : new Challenge.Progress(p.getInt("current"), p.getInt("target"), p.getInt("percent"),
                        p.getBoolean("completed")));
    }

    public static Challenge challengeResponse(JSONObject root) throws ApiException {
        return safely(() -> challenge(root));
    }

    public static List<Challenge> challenges(JSONObject root) throws ApiException {
        return safely(() -> {
            JSONArray items = root.getJSONArray("items");
            List<Challenge> list = new ArrayList<>(items.length());
            for (int i = 0; i < items.length(); i++) list.add(challenge(items.getJSONObject(i)));
            return list;
        });
    }

    // ----- places -----

    public static PlacesStatus placesStatus(JSONObject root) throws ApiException {
        return safely(() -> {
            boolean enabled = root.getBoolean("enabled");
            // Older servers send no "reason": treat "not enabled" as switched off.
            String reason = root.isNull("reason") ? null : root.optString("reason", null);
            if (!enabled && reason == null) reason = PlacesStatus.REASON_DISABLED;
            return new PlacesStatus(enabled, root.optString("provider", "none"), root.optString("attribution", ""),
                    strOrNull(root, "attributionUrl"), root.optBoolean("requiresArea", false), enabled ? null : reason);
        });
    }

    public static PlacesResult places(JSONObject root) throws ApiException {
        return safely(() -> {
            JSONArray items = root.getJSONArray("items");
            List<Place> list = new ArrayList<>(items.length());
            for (int i = 0; i < items.length(); i++) {
                JSONObject p = items.getJSONObject(i);
                list.add(new Place(str(p, "id"), str(p, "name"), strOrNull(p, "address"), p.getDouble("lat"),
                        p.getDouble("lng"), strOrNull(p, "mapsUrl")));
            }
            return new PlacesResult(str(root, "attribution"), strOrNull(root, "attributionUrl"),
                    Collections.unmodifiableList(list));
        });
    }
}
