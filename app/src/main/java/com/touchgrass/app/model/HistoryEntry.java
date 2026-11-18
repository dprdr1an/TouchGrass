package com.touchgrass.app.model;

/** A quest the user finished (or missed), with a friendly "when" label. */
public class HistoryEntry {

    private final String questId;
    private final String whenLabel;

    public HistoryEntry(String questId, String whenLabel) {
        this.questId = questId;
        this.whenLabel = whenLabel;
    }

    public String getQuestId() { return questId; }
    public String getWhenLabel() { return whenLabel; }
}
