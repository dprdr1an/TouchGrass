package com.touchgrass.app.model;

import java.time.LocalDate;
import java.util.List;

/** GET /me/progress?period=week. Outdoor time is self-reported via outdoor sessions only. */
public final class WeeklyProgress {

    private final LocalDate start;
    private final LocalDate end;
    private final boolean currentWeek;
    private final int totalMinutes;
    private final int goalMinutes;
    private final int goalPercent;
    private final int sessionsCount;
    private final OutdoorSession activeSession;
    private final List<DayBucket> days;
    private final List<Achievement> achievements;
    private final List<ActivityItem> recentActivity;

    public WeeklyProgress(LocalDate start, LocalDate end, boolean currentWeek, int totalMinutes, int goalMinutes,
                          int goalPercent, int sessionsCount, OutdoorSession activeSession, List<DayBucket> days,
                          List<Achievement> achievements, List<ActivityItem> recentActivity) {
        this.start = start;
        this.end = end;
        this.currentWeek = currentWeek;
        this.totalMinutes = totalMinutes;
        this.goalMinutes = goalMinutes;
        this.goalPercent = goalPercent;
        this.sessionsCount = sessionsCount;
        this.activeSession = activeSession;
        this.days = days;
        this.achievements = achievements;
        this.recentActivity = recentActivity;
    }

    public LocalDate getStart() { return start; }
    public LocalDate getEnd() { return end; }
    public boolean isCurrentWeek() { return currentWeek; }
    public int getTotalMinutes() { return totalMinutes; }
    public int getGoalMinutes() { return goalMinutes; }
    /** Can exceed 100. */
    public int getGoalPercent() { return goalPercent; }
    public int getSessionsCount() { return sessionsCount; }
    /** The running session, or null. */
    public OutdoorSession getActiveSession() { return activeSession; }
    public List<DayBucket> getDays() { return days; }
    public List<Achievement> getAchievements() { return achievements; }
    public List<ActivityItem> getRecentActivity() { return recentActivity; }
}
