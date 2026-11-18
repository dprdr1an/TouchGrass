package com.touchgrass.app.data;

/** Current Explore filters. Each section allows one choice. */
public class FilterState {

    public static final String[] CATEGORIES = {"Outdoors", "Social", "Creative", "Fitness", "Food", "Relax"};
    public static final String[] DIFFICULTIES = {"Any", "Easy", "Medium", "Hard"};
    public static final String[] DURATIONS = {"Under 30 min", "Under 1 hour", "1–2 hours", "Half day"};
    public static final String[] LOCATIONS = {"Near me", "Anywhere", "At home"};
    public static final String[] ACTIVITY_TYPES = {"Solo", "With friends", "Either"};

    /** null means every category. */
    public String category = "Outdoors";
    public String difficulty = "Any";
    /** null means any duration. */
    public String duration = "Under 1 hour";
    public String location = "Near me";
    public String activityType = "Either";

    public FilterState copy() {
        FilterState f = new FilterState();
        f.category = category;
        f.difficulty = difficulty;
        f.duration = duration;
        f.location = location;
        f.activityType = activityType;
        return f;
    }

    /** "Clear all" — the widest possible search. */
    public void clear() {
        category = null;
        difficulty = "Any";
        duration = null;
        location = "Anywhere";
        activityType = "Either";
    }
}
