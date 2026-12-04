package com.touchgrass.app.model;

import java.util.List;

/** Outcome of POST /me/quests/{id}/check-in. All values are decided by the server. */
public final class CheckInResult {

    private final UserQuest userQuest;
    private final boolean replayed;
    private final int xpAwarded;
    private final boolean leveledUp;
    private final List<String> unlockedAchievementNames;
    private final UserStats stats;

    public CheckInResult(UserQuest userQuest, boolean replayed, int xpAwarded, boolean leveledUp,
                         List<String> unlockedAchievementNames, UserStats stats) {
        this.userQuest = userQuest;
        this.replayed = replayed;
        this.xpAwarded = xpAwarded;
        this.leveledUp = leveledUp;
        this.unlockedAchievementNames = unlockedAchievementNames;
        this.stats = stats;
    }

    public UserQuest getUserQuest() { return userQuest; }
    public boolean isReplayed() { return replayed; }
    public int getXpAwarded() { return xpAwarded; }
    public boolean isLeveledUp() { return leveledUp; }
    public List<String> getUnlockedAchievementNames() { return unlockedAchievementNames; }
    public UserStats getStats() { return stats; }
    public String getQuestTitle() { return userQuest.getQuest().getTitle(); }
}
