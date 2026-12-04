package com.touchgrass.app.model;

import java.util.Locale;

/** A quest from the catalog (GET /api/v1/quests). Immutable; built by the API mapper. */
public final class Quest {

    private final String id;
    private final String slug;
    private final String title;
    private final String description;
    private final String category;
    private final String difficulty;
    private final int xpReward;
    private final int durationMinutes;
    private final String distanceLabel;
    private final String locationLabel;
    private final boolean atHome;
    private final boolean group;
    private final String availabilityLabel;
    private final Integer completionWindowHours;
    private final String tip;
    private final String imageKey;
    private final boolean featured;
    /** True when the signed-in user holds an active assignment for this quest. */
    private final boolean mine;

    public Quest(String id, String slug, String title, String description, String category,
                 String difficulty, int xpReward, int durationMinutes, String distanceLabel,
                 String locationLabel, boolean atHome, boolean group, String availabilityLabel,
                 Integer completionWindowHours, String tip, String imageKey, boolean featured,
                 boolean mine) {
        this.id = id;
        this.slug = slug;
        this.title = title;
        this.description = description;
        this.category = category;
        this.difficulty = difficulty;
        this.xpReward = xpReward;
        this.durationMinutes = durationMinutes;
        this.distanceLabel = distanceLabel;
        this.locationLabel = locationLabel;
        this.atHome = atHome;
        this.group = group;
        this.availabilityLabel = availabilityLabel;
        this.completionWindowHours = completionWindowHours;
        this.tip = tip;
        this.imageKey = imageKey;
        this.featured = featured;
        this.mine = mine;
    }

    public String getId() { return id; }
    public String getSlug() { return slug; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getCategory() { return category; }
    public String getDifficulty() { return difficulty; }
    public int getXp() { return xpReward; }
    public int getDurationMinutes() { return durationMinutes; }
    public String getDistance() { return distanceLabel; }
    public String getLocation() { return locationLabel; }
    public boolean isAtHome() { return atHome; }
    public boolean isGroup() { return group; }
    /** May be null. */
    public String getAvailabilityLabel() { return availabilityLabel; }
    /** May be null: the deadline is then the end of the user's local day. */
    public Integer getCompletionWindowHours() { return completionWindowHours; }
    public String getTip() { return tip; }
    public String getImageKey() { return imageKey; }
    public boolean isFeatured() { return featured; }
    public boolean isMine() { return mine; }

    public String getXpLabel() {
        return "+" + xpReward + " XP";
    }

    /** "30 min", "1 hr", "2.5 hr" */
    public String getDurationLabel() {
        if (durationMinutes < 60) return durationMinutes + " min";
        if (durationMinutes % 60 == 0) return (durationMinutes / 60) + " hr";
        return String.format(Locale.US, "%.1f hr", durationMinutes / 60f);
    }
}
