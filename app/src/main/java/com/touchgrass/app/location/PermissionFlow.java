package com.touchgrass.app.location;

/**
 * Decides what the Nearby screen shows after a location-permission request. Pure logic so it can
 * be unit-tested; the Activity supplies the platform answers.
 */
public final class PermissionFlow {

    public enum Outcome {
        /** Go ahead and get one location fix. */
        GRANTED,
        /** Denied this time; asking again later is allowed. */
        DENIED,
        /** "Don't ask again" (or policy): only the system settings can grant it now. */
        PERMANENTLY_DENIED
    }

    private PermissionFlow() { }

    /**
     * @param granted             the request result
     * @param shouldShowRationale Activity#shouldShowRequestPermissionRationale after the request
     */
    public static Outcome afterRequest(boolean granted, boolean shouldShowRationale) {
        if (granted) return Outcome.GRANTED;
        // After a denial the platform returns false only when it will no longer show the dialog.
        return shouldShowRationale ? Outcome.DENIED : Outcome.PERMANENTLY_DENIED;
    }
}
