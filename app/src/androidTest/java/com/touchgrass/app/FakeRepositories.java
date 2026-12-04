package com.touchgrass.app;

import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.data.FilterState;
import com.touchgrass.app.model.Achievement;
import com.touchgrass.app.model.ActivityItem;
import com.touchgrass.app.model.CheckInResult;
import com.touchgrass.app.model.MyQuestsPage;
import com.touchgrass.app.model.NotificationsPage;
import com.touchgrass.app.model.Page;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.model.QuestDetail;
import com.touchgrass.app.model.UserProfile;
import com.touchgrass.app.model.UserQuest;
import com.touchgrass.app.model.UserStats;
import com.touchgrass.app.repo.AuthRepository;
import com.touchgrass.app.repo.ProfileRepository;
import com.touchgrass.app.repo.QuestRepository;

import java.time.Instant;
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

        @Override public CheckInResult checkIn(String userQuestId) {
            checkInCalls++;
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
}
