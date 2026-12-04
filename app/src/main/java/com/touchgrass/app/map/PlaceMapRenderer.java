package com.touchgrass.app.map;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import com.touchgrass.app.model.Place;

import java.util.List;

/**
 * Draws place results on a map. Optional: when no renderer is configured the Nearby screen shows
 * the list only. Implementations must follow their provider's display terms (Google Places results
 * may only be drawn on a Google map).
 */
public interface PlaceMapRenderer {

    /** Creates the map view inside the container. */
    View attach(ViewGroup container, Bundle savedState);

    void show(List<Place> places);

    void onResume();

    void onPause();

    void onDestroy();

    void onLowMemory();

    void onSaveInstanceState(Bundle out);
}
