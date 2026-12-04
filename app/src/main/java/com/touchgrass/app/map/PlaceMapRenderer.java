package com.touchgrass.app.map;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import com.touchgrass.app.model.MapArea;
import com.touchgrass.app.model.Place;

import java.util.List;

/**
 * Draws place results on an interactive map. The screen talks only to this interface, so the
 * map library can change without touching screen logic. Implementations must follow their
 * provider's display terms (Google Places results may only be drawn on a Google map; see
 * {@link MapRenderers#choose}).
 */
public interface PlaceMapRenderer {

    /** Callbacks to the screen. Called on the main thread. */
    interface Listener {
        /** A marker was tapped. */
        void onMarkerSelected(String placeId);

        /** The user finished moving the map (pan/zoom). */
        void onCameraIdle();
    }

    /** Creates the map view inside the container and starts loading the map style. */
    View attach(ViewGroup container, Bundle savedState, Listener listener);

    /** Replaces the markers. With fitCamera, moves the camera to show them all. */
    void show(List<Place> places, boolean fitCamera);

    /** Highlights one marker (or none with null) and centres the map on it. */
    void select(String placeId);

    /** Moves the camera, e.g. to the user's one-off location fix. */
    void moveTo(double lat, double lng, double zoom);

    /** The visible area, or null until the map is ready. */
    MapArea visibleArea();

    /**
     * Attribution the screen must keep visible over the map, or null when the map library draws
     * the provider's required attribution itself (e.g. the Google logo).
     */
    String requiredAttribution();

    void onStart();

    void onResume();

    void onPause();

    void onStop();

    void onLowMemory();

    void onSaveInstanceState(Bundle out);

    /** Releases the map; the renderer must not hold on to the Activity afterwards. */
    void onDestroy();
}
