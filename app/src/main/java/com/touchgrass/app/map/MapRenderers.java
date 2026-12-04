package com.touchgrass.app.map;

import com.touchgrass.app.BuildConfig;
import com.touchgrass.app.model.PlacesStatus;

/** Picks the map renderer allowed for the server's place provider. */
public final class MapRenderers {

    /** Which map to draw. */
    public enum Kind {
        /** MapLibre + OpenFreeMap tiles: for OpenStreetMap results (no key). */
        MAPLIBRE,
        /** Google Maps SDK: required for Google Places results; needs MAPS_API_KEY. */
        GOOGLE,
        /** No map: Google results without a Google map key (list only). */
        NONE
    }

    /** Creates renderers; replaceable in instrumented tests. */
    public interface Factory {
        PlaceMapRenderer create(Kind kind);
    }

    private static final Factory DEFAULT_FACTORY = kind -> {
        switch (kind) {
            case MAPLIBRE: return new MapLibreRenderer();
            case GOOGLE: return new GoogleMapRenderer();
            default: return null;
        }
    };

    private static volatile Factory factory = DEFAULT_FACTORY;

    private MapRenderers() { }

    /**
     * Google's terms only allow Google Places results on a Google map, so they never go on the
     * OpenFreeMap map. Everything else (OpenStreetMap results) uses MapLibre + OpenFreeMap.
     */
    public static Kind choose(String provider, boolean googleMapsEnabled) {
        if (PlacesStatus.PROVIDER_GOOGLE.equals(provider)) return googleMapsEnabled ? Kind.GOOGLE : Kind.NONE;
        return Kind.MAPLIBRE;
    }

    /** The renderer for this provider in this build, or null for a list-only screen. */
    public static PlaceMapRenderer create(String provider) {
        Kind kind = choose(provider, BuildConfig.MAPS_ENABLED);
        return kind == Kind.NONE ? null : factory.create(kind);
    }

    /** For instrumented tests: draw with a fake instead of a real map. Pass null to restore. */
    public static void setFactoryForTests(Factory testFactory) {
        factory = testFactory == null ? DEFAULT_FACTORY : testFactory;
    }
}
