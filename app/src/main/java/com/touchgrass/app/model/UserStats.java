package com.touchgrass.app.model;

/** Progression numbers, always computed by the server. */
public final class UserStats {

    private final int totalXp;
    private final int level;
    private final String levelTitle;
    private final int xpIntoLevel;
    private final int xpPerLevel;
    private final int streakDays;
    private final int questsCompleted;
    private final int offlineHours;

    public UserStats(int totalXp, int level, String levelTitle, int xpIntoLevel, int xpPerLevel,
                     int streakDays, int questsCompleted, int offlineHours) {
        this.totalXp = totalXp;
        this.level = level;
        this.levelTitle = levelTitle;
        this.xpIntoLevel = xpIntoLevel;
        this.xpPerLevel = xpPerLevel;
        this.streakDays = streakDays;
        this.questsCompleted = questsCompleted;
        this.offlineHours = offlineHours;
    }

    public int getTotalXp() { return totalXp; }
    public int getLevel() { return level; }
    public String getLevelTitle() { return levelTitle; }
    public int getXpIntoLevel() { return xpIntoLevel; }
    public int getXpPerLevel() { return xpPerLevel; }
    public int getStreakDays() { return streakDays; }
    public int getQuestsCompleted() { return questsCompleted; }
    public int getOfflineHours() { return offlineHours; }
}
