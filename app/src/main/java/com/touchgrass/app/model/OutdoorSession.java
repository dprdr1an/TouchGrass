package com.touchgrass.app.model;

import java.time.Instant;

/** A self-reported outdoor session. Times come from the server. */
public final class OutdoorSession {

    public static final String ACTIVE = "active";
    public static final String FINISHED = "finished";
    public static final String ABANDONED = "abandoned";

    private final String id;
    private final String status;
    private final Instant startedAt;
    private final Instant endedAt;
    private final Integer creditedMinutes;
    private final boolean capped;

    public OutdoorSession(String id, String status, Instant startedAt, Instant endedAt, Integer creditedMinutes, boolean capped) {
        this.id = id;
        this.status = status;
        this.startedAt = startedAt;
        this.endedAt = endedAt;
        this.creditedMinutes = creditedMinutes;
        this.capped = capped;
    }

    public String getId() { return id; }
    public String getStatus() { return status; }
    public Instant getStartedAt() { return startedAt; }
    /** Null while running. */
    public Instant getEndedAt() { return endedAt; }
    /** Null while running; 0 for abandoned sessions. */
    public Integer getCreditedMinutes() { return creditedMinutes; }
    public boolean isCapped() { return capped; }
    public boolean isActive() { return ACTIVE.equals(status); }
}
