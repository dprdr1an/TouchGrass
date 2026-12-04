package com.touchgrass.app.model;

import java.util.List;

public final class NotificationsPage {

    private final List<AppNotification> items;
    private final int total;
    private final int unreadCount;

    public NotificationsPage(List<AppNotification> items, int total, int unreadCount) {
        this.items = items;
        this.total = total;
        this.unreadCount = unreadCount;
    }

    public List<AppNotification> getItems() { return items; }
    public int getTotal() { return total; }
    public int getUnreadCount() { return unreadCount; }
}
