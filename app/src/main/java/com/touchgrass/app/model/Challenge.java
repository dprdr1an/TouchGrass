package com.touchgrass.app.model;

import java.time.Instant;

/** A community challenge. Counts and progress are computed by the server from real records. */
public final class Challenge {

    public static final String ACTIVE = "active";
    public static final String UPCOMING = "upcoming";
    public static final String ENDED = "ended";
    public static final String METRIC_OUTDOOR_MINUTES = "outdoor_minutes";

    private final String id;
    private final String title;
    private final String description;
    private final String imageKey;
    private final String metric;
    private final String goalLabel;
    private final Instant startsAt;
    private final Instant endsAt;
    private final int durationDays;
    private final String status;
    private final int participantsCount;
    private final Instant joinedAt;
    private final Progress progress;

    /** The signed-in member's progress. */
    public static final class Progress {
        public final int current;
        public final int target;
        public final int percent;
        public final boolean completed;

        public Progress(int current, int target, int percent, boolean completed) {
            this.current = current;
            this.target = target;
            this.percent = percent;
            this.completed = completed;
        }
    }

    public Challenge(String id, String title, String description, String imageKey, String metric, String goalLabel,
                     Instant startsAt, Instant endsAt, int durationDays, String status, int participantsCount,
                     Instant joinedAt, Progress progress) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.imageKey = imageKey;
        this.metric = metric;
        this.goalLabel = goalLabel;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.durationDays = durationDays;
        this.status = status;
        this.participantsCount = participantsCount;
        this.joinedAt = joinedAt;
        this.progress = progress;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getImageKey() { return imageKey; }
    public String getMetric() { return metric; }
    public String getGoalLabel() { return goalLabel; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public int getDurationDays() { return durationDays; }
    public String getStatus() { return status; }
    public int getParticipantsCount() { return participantsCount; }
    public boolean isJoined() { return joinedAt != null; }
    public Instant getJoinedAt() { return joinedAt; }
    /** Null unless the signed-in user is a member. */
    public Progress getProgress() { return progress; }
    public boolean isEnded() { return ENDED.equals(status); }
}
