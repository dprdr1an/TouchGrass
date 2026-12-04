package com.touchgrass.app.map;

import com.touchgrass.app.BuildConfig;

/**
 * Map settings in one place, so the style URL or starting view can change without editing screen
 * logic. The style URL comes from local.properties (touchgrass.mapStyleUrl), defaulting to
 * OpenFreeMap's public "liberty" style (no key, no billing).
 */
public final class MapConfig {

    private MapConfig() { }

    public static final String STYLE_URL = BuildConfig.MAP_STYLE_URL;

    /**
     * Credits for the OpenFreeMap style: OpenFreeMap, the OpenMapTiles schema and OpenStreetMap
     * data (ODbL). Shown permanently under the map, in addition to MapLibre's own attribution
     * button, which lists the style's linked credits.
     */
    public static final String OPENFREEMAP_ATTRIBUTION =
            "OpenFreeMap © OpenMapTiles · Data © OpenStreetMap contributors";

    /** Where tapping the map credits goes: OpenStreetMap's copyright and licence page. */
    public static final String ATTRIBUTION_URL = "https://www.openstreetmap.org/copyright";

    /** Where the map opens before any search (configurable: touchgrass.mapDefaultLat/Lng). */
    public static final double DEFAULT_LAT = BuildConfig.MAP_DEFAULT_LAT;
    public static final double DEFAULT_LNG = BuildConfig.MAP_DEFAULT_LNG;
    public static final double DEFAULT_ZOOM = 13.0;
    /** Zoom used after "Use my location" or when one result is shown. */
    public static final double PLACE_ZOOM = 14.5;
}
