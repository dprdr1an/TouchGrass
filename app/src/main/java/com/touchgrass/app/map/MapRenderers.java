package com.touchgrass.app.map;

import com.touchgrass.app.BuildConfig;

/** Picks the map renderer for this build. */
public final class MapRenderers {

    private MapRenderers() { }

    /**
     * A Google map when the build has a Maps SDK key (local.properties MAPS_API_KEY), otherwise
     * null and the screen shows a list. Without a key the SDK would only show a blank map.
     */
    public static PlaceMapRenderer create() {
        return BuildConfig.MAPS_ENABLED ? new GoogleMapRenderer() : null;
    }
}
