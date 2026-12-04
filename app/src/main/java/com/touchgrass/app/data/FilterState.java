package com.touchgrass.app.data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The Explore filters (UI state, kept for the app session). The Filters screen edits a copy
 * and applies it only on "Show N quests". Each label maps to a documented API query value.
 */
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
        f.applyFrom(this);
        return f;
    }

    public void applyFrom(FilterState other) {
        category = other.category;
        difficulty = other.difficulty;
        duration = other.duration;
        location = other.location;
        activityType = other.activityType;
    }

    /** "Clear all": the widest possible search. */
    public void clear() {
        category = null;
        difficulty = "Any";
        duration = null;
        location = "Anywhere";
        activityType = "Either";
    }

    /** GET /api/v1/quests query parameters for these selections. */
    public Map<String, String> toQueryParams() {
        Map<String, String> p = new LinkedHashMap<>();
        if (category != null) p.put("category", category);
        if (difficulty != null && !"Any".equals(difficulty)) p.put("difficulty", difficulty);
        if (duration != null) {
            switch (duration) {
                case "Under 30 min": p.put("duration", "under30"); break;
                case "Under 1 hour": p.put("duration", "under60"); break;
                case "1–2 hours": p.put("duration", "60to120"); break;
                case "Half day": p.put("duration", "halfday"); break;
                default: break;
            }
        }
        if ("Near me".equals(location)) p.put("location", "near");
        else if ("At home".equals(location)) p.put("location", "home");
        if ("Solo".equals(activityType)) p.put("activity", "solo");
        else if ("With friends".equals(activityType)) p.put("activity", "group");
        return p;
    }
}
