package com.touchgrass.app.model;

import java.time.LocalDate;

/** One day of the weekly chart (dates are in the user's timezone, computed by the server). */
public final class DayBucket {

    private final LocalDate date;
    private final int outdoorMinutes;
    private final int questsCompleted;

    public DayBucket(LocalDate date, int outdoorMinutes, int questsCompleted) {
        this.date = date;
        this.outdoorMinutes = outdoorMinutes;
        this.questsCompleted = questsCompleted;
    }

    public LocalDate getDate() { return date; }
    public int getOutdoorMinutes() { return outdoorMinutes; }
    public int getQuestsCompleted() { return questsCompleted; }
}
