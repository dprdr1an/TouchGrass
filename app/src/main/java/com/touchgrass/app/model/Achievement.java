package com.touchgrass.app.model;

import androidx.annotation.DrawableRes;

public class Achievement {

    private final String name;
    private final String description;
    @DrawableRes private final int iconRes;
    private final boolean unlocked;

    public Achievement(String name, String description, int iconRes, boolean unlocked) {
        this.name = name;
        this.description = description;
        this.iconRes = iconRes;
        this.unlocked = unlocked;
    }

    public String getName() { return name; }
    public String getDescription() { return description; }
    public int getIconRes() { return iconRes; }
    public boolean isUnlocked() { return unlocked; }
}
