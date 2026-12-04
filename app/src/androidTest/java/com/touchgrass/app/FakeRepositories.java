package com.touchgrass.app;

import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.data.FilterState;
import com.touchgrass.app.model.Achievement;
import com.touchgrass.app.model.ActivityItem;
import com.touchgrass.app.location.LocationSource;
import com.touchgrass.app.model.Challenge;
import com.touchgrass.app.model.CheckInResult;
import com.touchgrass.app.model.DayBucket;
import com.touchgrass.app.model.MyQuestsPage;
import com.touchgrass.app.model.NotificationsPage;
import com.touchgrass.app.model.OutdoorSession;
import com.touchgrass.app.model.Page;
import com.touchgrass.app.model.Place;
import com.touchgrass.app.model.MapArea;
import com.touchgrass.app.model.PlacesResult;
import com.touchgrass.app.model.PlacesStatus;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.model.QuestDetail;
import com.touchgrass.app.model.UserProfile;
import com.touchgrass.app.model.UserQuest;
import com.touchgrass.app.model.UserStats;
import com.touchgrass.app.model.WeeklyProgress;
import com.touchgrass.app.repo.AuthRepository;
import com.touchgrass.app.repo.ChallengeRepository;
import com.touchgrass.app.repo.PlacesRepository;
import com.touchgrass.app.repo.ProfileRepository;
import com.touchgrass.app.repo.ProgressRepository;
import com.touchgrass.app.repo.QuestRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** In-memory fakes for UI tests. Each field can be changed per test to script responses or errors. */
public final class FakeRepositories {

    public static final Instant NOW = Instant.now();

    public static Quest quest(String id, String title) {
        return new Quest(id, id, title, "A short description.", "Outdoors", "Easy", 250, 30, "0.8 mi",
                "Riverside Park (demo)", false, false, null, null, "Bring water.", "hike", true, false);
    }

    public static UserStats stats() {
        return new UserStats(680, 1, "Explorer", 680, 1000, 3, 4, 2);
    }

    public static UserProfile profile() {
        return new UserProfile("u1", "alex@example.com", "Alex", null, "Asia/Manila", NOW, stats());
    }

    public static ApiException error(int status, String code, String message) {
        return new ApiException(status, code, message, null, "req-1");
    }

    public static final class Auth implements AuthRepository {
        public ApiException failure;
        public boolean session;
        public int calls;

        @Override public UserProfile register(String f, String e, String p, String tz) throws ApiException {
            calls++;
            if (failure != null) throw failure;
            session = true;
            return profile();
        }

        @Override public UserProfile login(String e, String p) throws ApiException {
            calls++;
            if (failure != null) throw failure;
            session = true;
            return profile();
        }

        @Override public void logout() { session = false; }
        @Override public void deleteAccount(String password) { session = false; }
        @Override public boolean hasSession() { return session; }
    }

    public static final class Quests implements QuestRepository {
        public List<Quest> catalog = new ArrayList<>(Collections.singletonList(quest("q1", "Golden Hour Walk")));
        public ApiException searchFailure;
        public String activeAssignmentId;
        public int acceptCalls;
        public int checkInCalls;

        @Override public Page<Quest> search(FilterState f, String q, int size) throws ApiException {
            if (searchFailure != null) throw searchFailure;
            return new Page<>(catalog, 1, size, catalog.size());
        }

        @Override public Page<Quest> recommended(int size) { return new Page<>(catalog, 1, size, catalog.size()); }

        @Override public QuestDetail detail(String id) {
            return new QuestDetail(quest(id, "Golden Hour Walk"), java.util.Arrays.asList("Go outside.", "Walk.", "Check in."),
                    activeAssignmentId, activeAssignmentId == null ? null : NOW.plusSeconds(3600));
        }

        @Override public MyQuestsPage myQuests(String status, int size) {
            List<UserQuest> items = new ArrayList<>();
            if (UserQuest.ACTIVE.equals(status) && activeAssignmentId != null) items.add(active());
            return new MyQuestsPage(items, activeAssignmentId == null ? 0 : 1, 0, 0);
        }

        @Override public UserQuest accept(String questId) {
            acceptCalls++;
            activeAssignmentId = "uq1";
            return active();
        }

        /** When set, check-in fails like the server would, and the quest stays active. */
        public ApiException checkInFailure;

        @Override public CheckInResult checkIn(String userQuestId) throws ApiException {
            checkInCalls++;
            if (checkInFailure != null) throw checkInFailure;
            activeAssignmentId = null;
            UserQuest done = new UserQuest("uq1", UserQuest.COMPLETED, NOW, NOW.plusSeconds(3600), NOW, null, 250, quest("q1", "Golden Hour Walk"));
            return new CheckInResult(done, false, 250, false, Collections.singletonList("First Step"), stats());
        }

        private UserQuest active() {
            return new UserQuest("uq1", UserQuest.ACTIVE, NOW, NOW.plusSeconds(3600), null, null, null, quest("q1", "Golden Hour Walk"));
        }
    }

    public static final class Profile implements ProfileRepository {
        @Override public UserProfile profile() { return FakeRepositories.profile(); }
        @Override public List<Achievement> achievements() { return Collections.emptyList(); }
        @Override public List<ActivityItem> recentActivity(int size) { return Collections.emptyList(); }
        @Override public NotificationsPage notifications(int size) { return new NotificationsPage(Collections.emptyList(), 0, 0); }
        @Override public int unreadNotificationCount() { return 0; }
        @Override public int markNotificationsRead(List<String> ids) { return 0; }
    }

    /** A container with the given auth/quests and default fakes for everything else. */
    public static AppContainer container(Auth auth, Quests quests) {
        return new AppContainer(auth, quests, new Profile(), new Progress(), new Challenges(), new Places(), new Location());
    }

    public static final class Progress implements ProgressRepository {
        public ApiException weekFailure;
        public OutdoorSession active;
        public int finishedMinutes;
        public int startCalls;
        public int finishCalls;

        @Override public WeeklyProgress week() throws ApiException {
            if (weekFailure != null) throw weekFailure;
            LocalDate monday = LocalDate.now().with(java.time.DayOfWeek.MONDAY);
            List<DayBucket> days = new ArrayList<>();
            for (int i = 0; i < 7; i++) days.add(new DayBucket(monday.plusDays(i), i == 0 ? finishedMinutes : 0, 0));
            List<Achievement> badges = Collections.singletonList(
                    new Achievement("a1", "on-fire", "On Fire", "Keep a 7-day streak", "flame", null, 3, 7));
            int percent = finishedMinutes * 100 / 120;
            return new WeeklyProgress(monday, monday.plusDays(6), true, finishedMinutes, 120, percent,
                    finishedMinutes > 0 ? 1 : 0, active, days, badges, Collections.emptyList());
        }

        @Override public OutdoorSession startSession() {
            startCalls++;
            if (active == null) active = new OutdoorSession("s1", OutdoorSession.ACTIVE, Instant.now().minusSeconds(60), null, null, false);
            return active;
        }

        @Override public OutdoorSession finishSession(String id) {
            finishCalls++;
            active = null;
            finishedMinutes += 30;
            return new OutdoorSession(id, OutdoorSession.FINISHED, Instant.now().minusSeconds(1800), Instant.now(), 30, false);
        }
    }

    public static Challenge challenge(String id, boolean joined, int participants) {
        Instant start = Instant.now().minus(1, ChronoUnit.DAYS);
        return new Challenge(id, "Trail Explorer Challenge", "Complete five outdoor quests.", "hike", "quests_completed",
                "Complete 5 outdoor quests", start, start.plus(7, ChronoUnit.DAYS), 7, Challenge.ACTIVE, participants,
                joined ? Instant.now() : null, joined ? new Challenge.Progress(0, 5, 0, false) : null);
    }

    public static final class Challenges implements ChallengeRepository {
        public boolean joined;
        public int joinCalls;
        public int leaveCalls;
        public ApiException failure;

        private Challenge current() {
            return challenge("c1", joined, joined ? 1 : 0);
        }

        @Override public List<Challenge> active() throws ApiException {
            if (failure != null) throw failure;
            return Collections.singletonList(current());
        }

        @Override public List<Challenge> joined() throws ApiException {
            if (failure != null) throw failure;
            return joined ? Collections.singletonList(current()) : Collections.emptyList();
        }

        @Override public Challenge detail(String id) throws ApiException {
            if (failure != null) throw failure;
            return current();
        }

        @Override public Challenge join(String id) {
            joinCalls++;
            joined = true;
            return current();
        }

        @Override public void leave(String id) {
            leaveCalls++;
            joined = false;
        }
    }

    public static final class Places implements PlacesRepository {
        public boolean enabled = true;
        /** Server has a provider selected but no usable key (status reason "misconfigured"). */
        public boolean misconfigured;
        /** Provider reported by /places/status ("google", "osm", ...). */
        public String provider = "google";
        /** OpenStreetMap-style provider: searches need an area or a point. */
        public boolean requiresArea;
        public String attribution = "Google Maps";
        public String attributionUrl;
        /** Searches succeed with no results. */
        public boolean empty;
        public List<Place> items = Collections.singletonList(
                new Place("p1", "Sample Park (test)", "1 Example Rd", 14.6, 121.0, null));
        public ApiException statusFailure;
        public ApiException failure;
        public int nearbyCalls;
        public int searchCalls;
        public int areaCalls;
        public MapArea lastArea;
        public String lastAreaQuery;

        /** Switches this fake to the free OpenStreetMap provider (no keys). */
        public Places osm() {
            provider = "osm";
            requiresArea = true;
            attribution = "© OpenStreetMap contributors";
            attributionUrl = "https://www.openstreetmap.org/copyright";
            return this;
        }

        private PlacesResult result() throws ApiException {
            if (failure != null) throw failure;
            return new PlacesResult(attribution, attributionUrl, empty ? Collections.<Place>emptyList() : items);
        }

        @Override public PlacesStatus status() throws ApiException {
            if (statusFailure != null) throw statusFailure;
            if (misconfigured) return new PlacesStatus(false, "", PlacesStatus.REASON_MISCONFIGURED);
            return new PlacesStatus(enabled, enabled ? provider : "none", enabled ? attribution : "",
                    enabled ? attributionUrl : null, requiresArea, enabled ? null : PlacesStatus.REASON_DISABLED);
        }

        @Override public PlacesResult nearby(double lat, double lng, int radius) throws ApiException {
            nearbyCalls++;
            return result();
        }

        @Override public PlacesResult search(String q, Double lat, Double lng) throws ApiException {
            searchCalls++;
            return result();
        }

        @Override public PlacesResult area(MapArea area, String query) throws ApiException {
            areaCalls++;
            lastArea = area;
            lastAreaQuery = query;
            return result();
        }
    }

    public static final class Location implements LocationSource {
        public boolean permission;
        public Fix fix = new Fix(14.6, 121.0);

        @Override public boolean hasPermission() { return permission; }

        @Override public Fix currentLocation(long timeoutMillis) { return permission ? fix : null; }
    }
}
