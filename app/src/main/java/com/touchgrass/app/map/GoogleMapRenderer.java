package com.touchgrass.app.map;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.MapView;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.touchgrass.app.R;
import com.touchgrass.app.model.MapArea;
import com.touchgrass.app.model.Place;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Google Maps SDK for Android renderer, used only for Google Places results (Google's terms) and
 * only when the build has a Maps key (BuildConfig.MAPS_ENABLED). The Google logo and attribution
 * are drawn by the SDK. The my-location layer is never enabled: the app takes one-off fixes only.
 */
public final class GoogleMapRenderer implements PlaceMapRenderer {

    private static final String KEY_STATE = "googlemap";

    private MapView mapView;
    private GoogleMap map;
    private Listener listener;
    private List<Place> places = Collections.emptyList();
    private String selectedId;
    private boolean pendingFit;

    @Override
    public View attach(ViewGroup container, Bundle savedState, Listener screenListener) {
        listener = screenListener;
        mapView = new MapView(container.getContext());
        mapView.setContentDescription(container.getContext().getString(R.string.cd_places_map));
        container.addView(mapView, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        mapView.onCreate(savedState == null ? null : savedState.getBundle(KEY_STATE));
        mapView.getMapAsync(googleMap -> {
            if (mapView == null) return;
            map = googleMap;
            map.getUiSettings().setMapToolbarEnabled(true);
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(
                    new LatLng(MapConfig.DEFAULT_LAT, MapConfig.DEFAULT_LNG), (float) MapConfig.DEFAULT_ZOOM));
            map.setOnMarkerClickListener(marker -> {
                Object tag = marker.getTag();
                if (tag instanceof String && listener != null) listener.onMarkerSelected((String) tag);
                return false; // keep the default (show title, centre)
            });
            map.setOnCameraIdleListener(() -> {
                if (listener != null) listener.onCameraIdle();
            });
            draw();
            if (pendingFit) fit();
        });
        return mapView;
    }

    @Override
    public void show(List<Place> results, boolean fitCamera) {
        places = new ArrayList<>(results);
        draw();
        if (fitCamera) {
            if (map == null) pendingFit = true;
            else fit();
        }
    }

    @Override
    public void select(String placeId) {
        selectedId = placeId;
        draw();
        int i = PlaceMarkers.indexOf(places, placeId);
        if (map != null && i >= 0) {
            map.animateCamera(CameraUpdateFactory.newLatLng(new LatLng(places.get(i).getLat(), places.get(i).getLng())));
        }
    }

    @Override
    public void moveTo(double lat, double lng, double zoom) {
        if (map != null) map.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(lat, lng), (float) zoom));
    }

    @Override
    public MapArea visibleArea() {
        if (map == null) return null;
        LatLngBounds b = map.getProjection().getVisibleRegion().latLngBounds;
        return new MapArea(b.southwest.latitude, b.southwest.longitude, b.northeast.latitude, b.northeast.longitude);
    }

    @Override
    public String requiredAttribution() {
        return null; // the SDK draws the Google logo itself
    }

    private void draw() {
        if (map == null) return;
        map.clear();
        for (PlaceMarkers.Marker m : PlaceMarkers.markers(places, selectedId)) {
            Marker marker = map.addMarker(new MarkerOptions()
                    .position(new LatLng(m.lat, m.lng))
                    .title(m.title)
                    .icon(BitmapDescriptorFactory.defaultMarker(
                            m.selected ? BitmapDescriptorFactory.HUE_ORANGE : BitmapDescriptorFactory.HUE_GREEN)));
            if (marker != null) marker.setTag(m.id);
        }
    }

    private void fit() {
        pendingFit = false;
        if (map == null || places.isEmpty() || mapView == null) return;
        MapArea box = PlaceMarkers.bounds(places);
        if (box == null) {
            moveTo(places.get(0).getLat(), places.get(0).getLng(), MapConfig.PLACE_ZOOM);
            return;
        }
        LatLngBounds bounds = new LatLngBounds.Builder()
                .include(new LatLng(box.south, box.west))
                .include(new LatLng(box.north, box.east))
                .build();
        int pad = (int) (40 * mapView.getResources().getDisplayMetrics().density);
        if (mapView.getWidth() > 0) map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, pad));
        else map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 400, 400, pad));
    }

    @Override public void onStart() { if (mapView != null) mapView.onStart(); }

    @Override public void onResume() { if (mapView != null) mapView.onResume(); }

    @Override public void onPause() { if (mapView != null) mapView.onPause(); }

    @Override public void onStop() { if (mapView != null) mapView.onStop(); }

    @Override public void onLowMemory() { if (mapView != null) mapView.onLowMemory(); }

    @Override
    public void onSaveInstanceState(Bundle out) {
        if (mapView == null) return;
        Bundle b = new Bundle();
        mapView.onSaveInstanceState(b);
        out.putBundle(KEY_STATE, b);
    }

    @Override
    public void onDestroy() {
        if (map != null) {
            map.setOnMarkerClickListener(null);
            map.setOnCameraIdleListener(null);
        }
        if (mapView != null) mapView.onDestroy();
        mapView = null;
        map = null;
        listener = null;
    }
}
