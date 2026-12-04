package com.touchgrass.app.model;

/** Whether this server can search places right now, and how (GET /places/status). */
public final class PlacesStatus {

    /** PLACES_PROVIDER=none on the server. */
    public static final String REASON_DISABLED = "disabled";
    /** A provider is selected but the server can't use it yet (missing key or contact). */
    public static final String REASON_MISCONFIGURED = "misconfigured";
    public static final String PROVIDER_GOOGLE = "google";

    private final boolean enabled;
    private final String provider;
    private final String attribution;
    private final String attributionUrl;
    private final boolean requiresArea;
    private final String reason;

    public PlacesStatus(boolean enabled, String attribution) {
        this(enabled, attribution, enabled ? null : REASON_DISABLED);
    }

    public PlacesStatus(boolean enabled, String attribution, String reason) {
        this(enabled, enabled ? "osm" : "none", attribution, null, false, reason);
    }

    public PlacesStatus(boolean enabled, String provider, String attribution, String attributionUrl,
                        boolean requiresArea, String reason) {
        this.enabled = enabled;
        this.provider = provider;
        this.attribution = attribution;
        this.attributionUrl = attributionUrl;
        this.requiresArea = requiresArea;
        this.reason = reason;
    }

    public boolean isEnabled() { return enabled; }
    /** "osm", "google", "none", … */
    public String getProvider() { return provider; }
    public String getAttribution() { return attribution; }
    /** Licence/terms link for the attribution, or null. */
    public String getAttributionUrl() { return attributionUrl; }
    /** True when name search must be limited to a map area or point (OpenStreetMap). */
    public boolean requiresArea() { return requiresArea; }
    /** Null when enabled; otherwise {@link #REASON_DISABLED} or {@link #REASON_MISCONFIGURED}. */
    public String getReason() { return reason; }
    public boolean isMisconfigured() { return REASON_MISCONFIGURED.equals(reason); }
}
