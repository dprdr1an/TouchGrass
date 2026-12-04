package com.touchgrass.app.model;

import java.time.Instant;
import java.util.Locale;

/** GET /api/v1/me. `stats` is null in auth responses (which carry only the user). */
public final class UserProfile {

    private final String id;
    private final String email;
    private final String firstName;
    private final String lastName;
    private final String timezone;
    private final Instant createdAt;
    private final UserStats stats;

    public UserProfile(String id, String email, String firstName, String lastName, String timezone,
                       Instant createdAt, UserStats stats) {
        this.id = id;
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.timezone = timezone;
        this.createdAt = createdAt;
        this.stats = stats;
    }

    public String getId() { return id; }
    public String getEmail() { return email; }
    public String getFirstName() { return firstName; }
    /** May be null. */
    public String getLastName() { return lastName; }
    public String getTimezone() { return timezone; }
    public Instant getCreatedAt() { return createdAt; }
    public UserStats getStats() { return stats; }

    public String getFullName() {
        return lastName == null || lastName.isEmpty() ? firstName : firstName + " " + lastName;
    }

    public String getInitial() {
        return firstName == null || firstName.isEmpty() ? "?" : firstName.substring(0, 1).toUpperCase(Locale.US);
    }
}
