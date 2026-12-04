package com.touchgrass.app.model;

import java.time.Instant;

/** One of the user's quest assignments (active, completed or expired). */
public final class UserQuest {

    public static final String ACTIVE = "active";
    public static final String COMPLETED = "completed";
    public static final String EXPIRED = "expired";

    private final String id;
    private final String status;
    private final Instant acceptedAt;
    private final Instant dueAt;
    private final Instant completedAt;
    private final Instant expiredAt;
    private final Integer xpAwarded;
    private final Quest quest;

    public UserQuest(String id, String status, Instant acceptedAt, Instant dueAt, Instant completedAt,
                     Instant expiredAt, Integer xpAwarded, Quest quest) {
        this.id = id;
        this.status = status;
        this.acceptedAt = acceptedAt;
        this.dueAt = dueAt;
        this.completedAt = completedAt;
        this.expiredAt = expiredAt;
        this.xpAwarded = xpAwarded;
        this.quest = quest;
    }

    public String getId() { return id; }
    public String getStatus() { return status; }
    public Instant getAcceptedAt() { return acceptedAt; }
    public Instant getDueAt() { return dueAt; }
    public Instant getCompletedAt() { return completedAt; }
    public Instant getExpiredAt() { return expiredAt; }
    /** Null unless completed. 0 for a same-day repeat. */
    public Integer getXpAwarded() { return xpAwarded; }
    public Quest getQuest() { return quest; }
    public boolean isActive() { return ACTIVE.equals(status); }
}
