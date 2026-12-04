package com.touchgrass.app.util;

import com.touchgrass.app.R;

/** Maps server-provided keys to bundled drawables. Unknown keys fall back safely. */
public final class Icons {

    private Icons() { }

    /**
     * Quest illustrations are bundled with the app (res/drawable-nodpi/quest_*.webp); the API only
     * sends a provider-neutral key. Keep in sync with QUEST_IMAGE_KEYS in the backend seed.
     * Unknown or missing keys get a neutral outdoor scene in the same style.
     */
    public static int questPhoto(String imageKey) {
        if (imageKey == null) return R.drawable.quest_default;
        switch (imageKey) {
            case "golden_hour": return R.drawable.quest_golden_hour;
            case "park_loop": return R.drawable.quest_park_loop;
            case "picnic": return R.drawable.quest_picnic;
            case "sketch_park": return R.drawable.quest_sketch_park;
            case "call_someone": return R.drawable.quest_call_someone;
            case "tree_spotting": return R.drawable.quest_tree_spotting;
            case "bird_watch": return R.drawable.quest_bird_watch;
            case "bike_brunch": return R.drawable.quest_bike_brunch;
            case "hilltop_hike": return R.drawable.quest_hilltop_hike;
            case "plant_something": return R.drawable.quest_plant_something;
            case "no_phone_coffee": return R.drawable.quest_no_phone_coffee;
            case "farmers_market": return R.drawable.quest_farmers_market;
            case "sunrise_stretch": return R.drawable.quest_sunrise_stretch;
            case "trail_run": return R.drawable.quest_trail_run;
            case "frisbee": return R.drawable.quest_frisbee;
            case "cloud_watch": return R.drawable.quest_cloud_watch;
            case "stargazing": return R.drawable.quest_stargazing;
            default: return R.drawable.quest_default;
        }
    }

    /** Challenge cover art bundled with the app; the API only names it. */
    public static int challengeCover(String imageKey) {
        if ("hills".equals(imageKey)) return R.drawable.illustration_welcome;
        return R.drawable.photo_hike;
    }

    public static int achievement(String iconKey) {
        if (iconKey == null) return R.drawable.ic_sparkles;
        switch (iconKey) {
            case "leaf": return R.drawable.ic_leaf;
            case "flame": return R.drawable.ic_flame;
            case "flag": return R.drawable.ic_flag;
            case "user": return R.drawable.ic_user;
            case "sun": return R.drawable.ic_sun;
            case "pin": return R.drawable.ic_pin;
            case "clock": return R.drawable.ic_clock;
            case "trophy": return R.drawable.ic_trophy;
            default: return R.drawable.ic_sparkles;
        }
    }

    /** {icon, tile background, icon tint color} for a notification type. */
    public static int[] notification(String type) {
        if (type == null) type = "";
        switch (type) {
            case "quest_completed": return new int[]{R.drawable.ic_check, R.drawable.bg_icon_tile_soft, R.color.green};
            case "quest_expired": return new int[]{R.drawable.ic_clock, R.drawable.bg_icon_tile_orange, R.color.orange_dark};
            case "achievement_unlocked": return new int[]{R.drawable.ic_sparkles, R.drawable.bg_icon_tile_yellow, R.color.yellow_dark};
            case "level_up": return new int[]{R.drawable.ic_trophy, R.drawable.bg_icon_tile_yellow, R.color.yellow_dark};
            default: return new int[]{R.drawable.ic_leaf, R.drawable.bg_icon_tile_light, R.color.green};
        }
    }
}
