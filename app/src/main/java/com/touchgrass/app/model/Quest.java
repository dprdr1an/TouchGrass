package com.touchgrass.app.model;

import androidx.annotation.DrawableRes;

/** A real-world "side quest" the user can accept and complete. */
public class Quest {

    private final String id;
    private final String title;
    private final String category;
    private final String difficulty;
    private final int xp;
    private final int durationMinutes;
    private final String distance;
    private final String location;
    private final boolean atHome;
    private final boolean withFriends;
    private final String deadline;
    private final String description;
    private final String[] steps;
    private final String tip;
    @DrawableRes
    private final int imageRes;

    public Quest(String id, String title, String category, String difficulty, int xp,
                 int durationMinutes, String distance, String location, boolean atHome,
                 boolean withFriends, String deadline, String description, String[] steps,
                 String tip, @DrawableRes int imageRes) {
        this.id = id;
        this.title = title;
        this.category = category;
        this.difficulty = difficulty;
        this.xp = xp;
        this.durationMinutes = durationMinutes;
        this.distance = distance;
        this.location = location;
        this.atHome = atHome;
        this.withFriends = withFriends;
        this.deadline = deadline;
        this.description = description;
        this.steps = steps;
        this.tip = tip;
        this.imageRes = imageRes;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getCategory() { return category; }
    public String getDifficulty() { return difficulty; }
    public int getXp() { return xp; }
    public int getDurationMinutes() { return durationMinutes; }
    public String getDistance() { return distance; }
    public String getLocation() { return location; }
    public boolean isAtHome() { return atHome; }
    public boolean isWithFriends() { return withFriends; }
    public String getDeadline() { return deadline; }
    public String getDescription() { return description; }
    public String[] getSteps() { return steps; }
    public String getTip() { return tip; }
    public int getImageRes() { return imageRes; }

    public String getXpLabel() {
        return "+" + xp + " XP";
    }

    /** "30 min", "1 hr", "2.5 hr" */
    public String getDurationLabel() {
        if (durationMinutes < 60) {
            return durationMinutes + " min";
        }
        if (durationMinutes % 60 == 0) {
            return (durationMinutes / 60) + " hr";
        }
        return String.format(java.util.Locale.US, "%.1f hr", durationMinutes / 60f);
    }
}
