package com.touchgrass.app.model;

/** Whether this server can search places right now (GET /places/status). */
public final class PlacesStatus {

    /** PLACES_PROVIDER=none on the server. */
    public static final String REASON_DISABLED = "disabled";
    /** A provider is selected but the server has no usable key. */
    public static final String REASON_MISCONFIGURED = "misconfigured";

    private final boolean enabled;
    private final String attribution;
    private final String reason;

    public PlacesStatus(boolean enabled, String attribution) {
        this(enabled, attribution, enabled ? null : REASON_DISABLED);
    }

    public PlacesStatus(boolean enabled, String attribution, String reason) {
        this.enabled = enabled;
        this.attribution = attribution;
        this.reason = reason;
    }

    public boolean isEnabled() { return enabled; }
    public String getAttribution() { return attribution; }
    /** Null when enabled; otherwise {@link #REASON_DISABLED} or {@link #REASON_MISCONFIGURED}. */
    public String getReason() { return reason; }
    public boolean isMisconfigured() { return REASON_MISCONFIGURED.equals(reason); }
}
