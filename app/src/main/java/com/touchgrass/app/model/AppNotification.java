package com.touchgrass.app.model;

import androidx.annotation.DrawableRes;

public class AppNotification {

    /** What happens when the notification is tapped. */
    public enum Target { QUEST, MY_QUESTS, ACHIEVEMENTS }

    private final String title;
    private final String message;
    private final String time;
    @DrawableRes private final int iconRes;
    @DrawableRes private final int tileRes;
    private final int iconColorRes;
    private final Target target;
    private final String questId;
    private boolean read;

    public AppNotification(String title, String message, String time, int iconRes, int tileRes,
                           int iconColorRes, boolean read, Target target, String questId) {
        this.title = title;
        this.message = message;
        this.time = time;
        this.iconRes = iconRes;
        this.tileRes = tileRes;
        this.iconColorRes = iconColorRes;
        this.read = read;
        this.target = target;
        this.questId = questId;
    }

    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public String getTime() { return time; }
    public int getIconRes() { return iconRes; }
    public int getTileRes() { return tileRes; }
    public int getIconColorRes() { return iconColorRes; }
    public Target getTarget() { return target; }
    public String getQuestId() { return questId; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
}
