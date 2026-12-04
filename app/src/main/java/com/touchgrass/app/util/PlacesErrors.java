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
        /** The provider failed or timed out (502). */
        UPSTREAM,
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
            case "RATE_LIMITED": return Kind.RATE_LIMITED;
            case LOCATION_UNAVAILABLE: return Kind.LOCATION_UNAVAILABLE;
            default: break;
        }
        if (e.isNetworkError()) return Kind.NETWORK;
        if (e.getStatus() == 429) return Kind.RATE_LIMITED;
        if (e.getStatus() == 502) return Kind.UPSTREAM;
        return Kind.OTHER;
    }

    /** Retrying the same request can succeed (unlike disabled/misconfigured). */
    public static boolean retryable(Kind kind) {
        return kind == Kind.RATE_LIMITED || kind == Kind.UPSTREAM || kind == Kind.NETWORK
                || kind == Kind.LOCATION_UNAVAILABLE || kind == Kind.OTHER;
    }

    /** Place search can't work on this server right now: fall back to the user's maps app. */
    public static boolean serverUnavailable(Kind kind) {
        return kind == Kind.DISABLED || kind == Kind.MISCONFIGURED;
    }
}
