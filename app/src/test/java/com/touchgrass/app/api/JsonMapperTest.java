package com.touchgrass.app.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.touchgrass.app.model.Achievement;
import com.touchgrass.app.model.ActivityItem;
import com.touchgrass.app.model.AuthSession;
import com.touchgrass.app.model.CheckInResult;
import com.touchgrass.app.model.MyQuestsPage;
import com.touchgrass.app.model.NotificationsPage;
import com.touchgrass.app.model.Page;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.model.QuestDetail;
import com.touchgrass.app.model.UserProfile;
import com.touchgrass.app.model.UserQuest;
import com.touchgrass.app.testing.Fixtures;

import org.json.JSONObject;
import org.junit.Test;

import java.time.Instant;
import java.util.List;

/** Maps the backend's real responses (captured fixtures) into app models. */
public class JsonMapperTest {

    @Test
    public void authResponse_givesUserAndTokens() throws Exception {
        JSONObject json = Fixtures.json("auth_register");
        UserProfile user = JsonMapper.authUser(json);
        assertEquals("alex@example.com", user.getEmail());
        assertEquals("Alex", user.getFirstName());
        assertEquals("A", user.getInitial());
        assertNull(user.getLastName());
        assertNull(user.getStats());

        AuthSession session = JsonMapper.authSession(json);
        assertFalse(session.getAccessToken().isEmpty());
        assertFalse(session.getRefreshToken().isEmpty());
        assertNotNull(session.getAccessTokenExpiresAt());
        assertFalse("tokens are never printed", session.toString().contains(session.getRefreshToken()));
    }

    @Test
    public void profile_carriesServerStats() throws Exception {
        UserProfile p = JsonMapper.profile(Fixtures.json("me"));
        assertEquals(250, p.getStats().getTotalXp());
        assertEquals(1, p.getStats().getLevel());
        assertEquals("Explorer", p.getStats().getLevelTitle());
        assertEquals(250, p.getStats().getXpIntoLevel());
        assertEquals(1000, p.getStats().getXpPerLevel());
        assertEquals(1, p.getStats().getStreakDays());
        assertEquals(1, p.getStats().getQuestsCompleted());
        assertEquals("Asia/Manila", p.getTimezone());
    }

    @Test
    public void questPage_mapsItemsAndServerTotal() throws Exception {
        Page<Quest> page = JsonMapper.questPage(Fixtures.json("quests_list"));
        assertEquals(3, page.getItems().size());
        assertEquals(7, page.getTotal());
        Quest q = page.getItems().get(0);
        assertEquals("golden-hour-walk", q.getSlug());
        assertEquals("Outdoors", q.getCategory());
        assertEquals(250, q.getXp());
        assertEquals("+250 XP", q.getXpLabel());
        assertEquals("30 min", q.getDurationLabel());
        assertEquals("golden_hour", q.getImageKey());
        assertTrue(q.isFeatured());
        assertFalse(q.isMine());
        assertNull(q.getCompletionWindowHours());
    }

    @Test
    public void questDetail_includesStepsAndActiveAssignment() throws Exception {
        QuestDetail d = JsonMapper.questDetail(Fixtures.json("quest_detail"));
        assertEquals(3, d.getSteps().size());
        assertEquals("Head to Riverside Park before sunset.", d.getSteps().get(0));
        assertNotNull(d.getActiveAssignmentId());
        assertEquals(Instant.parse("2026-03-02T15:59:00Z"), d.getActiveDueAt());
        assertTrue(d.getQuest().isMine());
    }

    @Test
    public void myQuests_mapsAssignmentsAndTabCounts() throws Exception {
        MyQuestsPage active = JsonMapper.myQuests(Fixtures.json("me_quests_active"));
        assertEquals(1, active.getActiveCount());
        UserQuest uq = active.getItems().get(0);
        assertTrue(uq.isActive());
        assertNull(uq.getCompletedAt());
        assertNull(uq.getXpAwarded());

        MyQuestsPage done = JsonMapper.myQuests(Fixtures.json("me_quests_completed"));
        assertEquals(1, done.getCompletedCount());
        assertEquals(0, done.getActiveCount());
        assertEquals(UserQuest.COMPLETED, done.getItems().get(0).getStatus());
        assertEquals(Integer.valueOf(250), done.getItems().get(0).getXpAwarded());
    }

    @Test
    public void checkIn_mapsAwardBadgesAndStats() throws Exception {
        CheckInResult r = JsonMapper.checkIn(Fixtures.json("check_in"));
        assertFalse(r.isReplayed());
        assertEquals(250, r.getXpAwarded());
        assertFalse(r.isLeveledUp());
        assertEquals("Golden Hour Walk", r.getQuestTitle());
        assertTrue(r.getUnlockedAchievementNames().contains("First Step"));
        assertEquals(250, r.getStats().getTotalXp());
    }

    @Test
    public void achievementsNotificationsAndActivity() throws Exception {
        List<Achievement> badges = JsonMapper.achievements(Fixtures.json("me_achievements"));
        assertEquals(9, badges.size());
        assertTrue(badges.get(0).isUnlocked());
        assertEquals("leaf", badges.get(0).getIconKey());
        assertFalse(badges.get(1).isUnlocked());

        NotificationsPage notes = JsonMapper.notifications(Fixtures.json("me_notifications"));
        assertEquals(3, notes.getItems().size());
        assertEquals(3, notes.getUnreadCount());
        assertEquals(0, JsonMapper.unreadCount(Fixtures.json("me_notifications_read")));

        List<ActivityItem> activity = JsonMapper.activity(Fixtures.json("me_activity"));
        boolean sawCompletion = false;
        for (ActivityItem a : activity) {
            if (ActivityItem.QUEST_COMPLETED.equals(a.getType())) {
                sawCompletion = true;
                assertEquals(250, a.getXpDelta());
                assertEquals("Golden Hour Walk", a.getQuestTitle());
            }
        }
        assertTrue(sawCompletion);
    }

    @Test
    public void contractMismatch_becomesInvalidResponse_notACrash() throws Exception {
        try {
            JsonMapper.profile(new JSONObject("{\"id\":\"x\"}"));
            fail("expected ApiException");
        } catch (ApiException e) {
            assertEquals(ApiException.INVALID_RESPONSE, e.getCode());
        }
    }
}
