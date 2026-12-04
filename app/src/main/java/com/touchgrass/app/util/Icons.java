package com.touchgrass.app.util;

import com.touchgrass.app.R;

/** Maps server-provided keys to bundled drawables. Unknown keys fall back safely. */
public final class Icons {

    private Icons() { }

    /** Quest photos are bundled with the app; the API only names them. */
    public static int questPhoto(String imageKey) {
        // Only one photo ships today; new keys can be added here without an API change.
        return R.drawable.photo_hike;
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
