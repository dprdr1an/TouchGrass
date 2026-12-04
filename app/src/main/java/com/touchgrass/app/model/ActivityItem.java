package com.touchgrass.app.model;

import java.time.Instant;

/** One entry from the activity ledger (GET /api/v1/me/activity). */
public final class ActivityItem {

    public static final String QUEST_ACCEPTED = "quest_accepted";
    public static final String QUEST_COMPLETED = "quest_completed";
    public static final String QUEST_EXPIRED = "quest_expired";
    public static final String ACHIEVEMENT_UNLOCKED = "achievement_unlocked";
    public static final String LEVEL_UP = "level_up";
    public static final String OUTDOOR_SESSION_FINISHED = "outdoor_session_finished";
    public static final String CHALLENGE_JOINED = "challenge_joined";

    private final String id;
    private final String type;
    private final int xpDelta;
    private final Instant createdAt;
    private final String questId;
    private final String questTitle;
    private final String achievementName;
    private final String challengeTitle;
    private final Integer level;
    private final Integer minutes;

    public ActivityItem(String id, String type, int xpDelta, Instant createdAt, String questId, String questTitle) {
        this(id, type, xpDelta, createdAt, questId, questTitle, null, null, null, null);
    }

    public ActivityItem(String id, String type, int xpDelta, Instant createdAt, String questId, String questTitle,
                        String achievementName, String challengeTitle, Integer level, Integer minutes) {
        this.achievementName = achievementName;
        this.challengeTitle = challengeTitle;
        this.level = level;
        this.minutes = minutes;
        this.id = id;
        this.type = type;
        this.xpDelta = xpDelta;
        this.createdAt = createdAt;
        this.questId = questId;
        this.questTitle = questTitle;
    }

    public String getId() { return id; }
    public String getType() { return type; }
    public int getXpDelta() { return xpDelta; }
    public Instant getCreatedAt() { return createdAt; }
    public String getQuestId() { return questId; }
    public String getQuestTitle() { return questTitle; }
    public String getAchievementName() { return achievementName; }
    public String getChallengeTitle() { return challengeTitle; }
    public Integer getLevel() { return level; }
    /** Self-reported minutes for outdoor_session_finished. */
    public Integer getMinutes() { return minutes; }
}
