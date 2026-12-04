package com.touchgrass.app.util;

import com.touchgrass.app.api.ApiException;

/**
 * Sorts a failed Nearby Places request into the states the screen shows. Pure so it can be
 * unit-tested. Server-side problems (disabled, misconfigured) are never presented as something
 * the user can fix in the app.
 */
public final class PlacesErrors {

    public enum Kind {
        /** PLACES_PROVIDER=none on the server. */
        DISABLED,
        /** The provider rejected the server's key or project (owner must fix it). */
        MISCONFIGURED,
        /** Our per-user limit (429). */
        RATE_LIMITED,
        /** The provider failed or sent something we couldn't read (502). */
        UPSTREAM,
        /** The public provider (e.g. Overpass) is overloaded or our daily budget is used up (503). */
        BUSY,
        /** The provider took too long (504). */
        TIMEOUT,
        /** The visible map area is too big to search; zoom in. */
        AREA_TOO_LARGE,
        /** This provider can only search within an area (no global name search). */
        AREA_REQUIRED,
        /** The phone couldn't reach our server. */
        NETWORK,
        /** No location fix (location services off, timeout). */
        LOCATION_UNAVAILABLE,
        /** Anything else. */
        OTHER
    }

    public static final String LOCATION_UNAVAILABLE = "LOCATION_UNAVAILABLE";

    private PlacesErrors() { }

    public static Kind kind(ApiException e) {
        String code = e.getCode() == null ? "" : e.getCode();
        switch (code) {
            case "PLACES_DISABLED": return Kind.DISABLED;
            case "PLACES_MISCONFIGURED": return Kind.MISCONFIGURED;
            case "PLACES_UPSTREAM_ERROR": return Kind.UPSTREAM;
            case "PLACES_BUSY": return Kind.BUSY;
            case "PLACES_TIMEOUT": return Kind.TIMEOUT;
            case "PLACES_AREA_TOO_LARGE": return Kind.AREA_TOO_LARGE;
            case "PLACES_AREA_REQUIRED": return Kind.AREA_REQUIRED;
            case "RATE_LIMITED": return Kind.RATE_LIMITED;
            case LOCATION_UNAVAILABLE: return Kind.LOCATION_UNAVAILABLE;
            default: break;
        }
        if (e.isNetworkError()) return Kind.NETWORK;
        if (e.getStatus() == 429) return Kind.RATE_LIMITED;
        if (e.getStatus() == 502) return Kind.UPSTREAM;
        if (e.getStatus() == 503) return Kind.BUSY;
        if (e.getStatus() == 504) return Kind.TIMEOUT;
        return Kind.OTHER;
    }

    /**
     * Retrying the same request can succeed (unlike disabled/misconfigured, or an area that must
     * change first). Retries are always manual: the screen never retries on its own, so a busy
     * public server isn't hammered.
     */
    public static boolean retryable(Kind kind) {
        return kind == Kind.RATE_LIMITED || kind == Kind.UPSTREAM || kind == Kind.NETWORK
                || kind == Kind.BUSY || kind == Kind.TIMEOUT
                || kind == Kind.LOCATION_UNAVAILABLE || kind == Kind.OTHER;
    }

    /** Place search can't work on this server right now: fall back to the user's maps app. */
    public static boolean serverUnavailable(Kind kind) {
        return kind == Kind.DISABLED || kind == Kind.MISCONFIGURED;
    }
}
