package com.touchgrass.app.location;

/**
 * One-shot, foreground-only device location. Used only when the user taps "Use my location";
 * the app never tracks location in the background and never stores a fix.
 */
public interface LocationSource {

    /** A single approximate fix. */
    final class Fix {
        public final double lat;
        public final double lng;

        public Fix(double lat, double lng) {
            this.lat = lat;
            this.lng = lng;
        }
    }

    /** True when the user has granted (approximate) location permission. */
    boolean hasPermission();

    /**
     * Blocking: call off the main thread, after permission is granted. Returns null when no fix is
     * available in time (location services off, no provider, timeout).
     */
    Fix currentLocation(long timeoutMillis);
}
