package com.touchgrass.app.model;

import java.time.Instant;

public final class Achievement {

    private final String id;
    private final String slug;
    private final String name;
    private final String description;
    private final String iconKey;
    private final Instant unlockedAt;

    public Achievement(String id, String slug, String name, String description, String iconKey, Instant unlockedAt) {
        this.id = id;
        this.slug = slug;
        this.name = name;
        this.description = description;
        this.iconKey = iconKey;
        this.unlockedAt = unlockedAt;
    }

    public String getId() { return id; }
    public String getSlug() { return slug; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getIconKey() { return iconKey; }
    /** Null while locked. */
    public Instant getUnlockedAt() { return unlockedAt; }
    public boolean isUnlocked() { return unlockedAt != null; }
}
