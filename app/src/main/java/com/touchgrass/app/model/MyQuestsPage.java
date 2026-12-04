package com.touchgrass.app.model;

import java.util.List;

/** GET /me/quests: one status tab plus counts for all three tabs. */
public final class MyQuestsPage {

    private final List<UserQuest> items;
    private final int activeCount;
    private final int completedCount;
    private final int expiredCount;

    public MyQuestsPage(List<UserQuest> items, int activeCount, int completedCount, int expiredCount) {
        this.items = items;
        this.activeCount = activeCount;
        this.completedCount = completedCount;
        this.expiredCount = expiredCount;
    }

    public List<UserQuest> getItems() { return items; }
    public int getActiveCount() { return activeCount; }
    public int getCompletedCount() { return completedCount; }
    public int getExpiredCount() { return expiredCount; }
}
