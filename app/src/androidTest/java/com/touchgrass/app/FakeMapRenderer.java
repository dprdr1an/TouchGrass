package com.touchgrass.app;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import com.touchgrass.app.map.MapConfig;
import com.touchgrass.app.map.PlaceMapRenderer;
import com.touchgrass.app.model.MapArea;
import com.touchgrass.app.model.Place;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stands in for the real map in instrumented tests (no GL, tiles or network). Records what the
 * screen asked it to draw, and lets tests play the map's side (marker taps, camera moves).
 */
public final class FakeMapRenderer implements PlaceMapRenderer {

    /** What "the camera" currently shows: central Manila, small enough to search. */
    public MapArea area = new MapArea(14.55, 120.97, 14.60, 121.02);
    public Listener listener;
    public List<Place> shown = Collections.emptyList();
    public String selected;
    public int fitCalls;
    public int moveCalls;
    public boolean started;
    public boolean resumed;
    public boolean destroyed;

    @Override
    public View attach(ViewGroup container, Bundle savedState, Listener screenListener) {
        listener = screenListener;
        View v = new View(container.getContext());
        container.addView(v, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return v;
    }

    @Override
    public void show(List<Place> places, boolean fitCamera) {
        shown = new ArrayList<>(places);
        if (fitCamera) fitCalls++;
    }

    @Override public void select(String placeId) { selected = placeId; }

    @Override public void moveTo(double lat, double lng, double zoom) { moveCalls++; }

    @Override public MapArea visibleArea() { return area; }

    @Override public String requiredAttribution() { return MapConfig.OPENFREEMAP_ATTRIBUTION; }

    @Override public void onStart() { started = true; }

    @Override public void onResume() { resumed = true; }

    @Override public void onPause() { resumed = false; }

    @Override public void onStop() { started = false; }

    @Override public void onLowMemory() { }

    @Override public void onSaveInstanceState(Bundle out) { }

    @Override
    public void onDestroy() {
        destroyed = true;
        listener = null; // like the real renderers: never outlive the Activity
    }
}
