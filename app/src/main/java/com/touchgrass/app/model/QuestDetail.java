package com.touchgrass.app.model;

import java.time.Instant;
import java.util.List;

/** GET /api/v1/quests/{id}: the quest, its steps, and the caller's active assignment (if any). */
public final class QuestDetail {

    private final Quest quest;
    private final List<String> steps;
    private final String activeAssignmentId;
    private final Instant activeDueAt;

    public QuestDetail(Quest quest, List<String> steps, String activeAssignmentId, Instant activeDueAt) {
        this.quest = quest;
        this.steps = steps;
        this.activeAssignmentId = activeAssignmentId;
        this.activeDueAt = activeDueAt;
    }

    public Quest getQuest() { return quest; }
    public List<String> getSteps() { return steps; }
    /** Null when the user doesn't hold this quest. */
    public String getActiveAssignmentId() { return activeAssignmentId; }
    public Instant getActiveDueAt() { return activeDueAt; }
}
