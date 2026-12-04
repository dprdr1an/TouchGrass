package com.touchgrass.app.model;

import java.time.Instant;

/** One entry from the activity ledger (GET /api/v1/me/activity). */
public final class ActivityItem {

    public static final String QUEST_COMPLETED = "quest_completed";

    private final String id;
    private final String type;
    private final int xpDelta;
    private final Instant createdAt;
    private final String questId;
    private final String questTitle;

    public ActivityItem(String id, String type, int xpDelta, Instant createdAt, String questId, String questTitle) {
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
}
