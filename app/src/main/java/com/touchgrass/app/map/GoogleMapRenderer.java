package com.touchgrass.app.map;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.MapView;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.touchgrass.app.model.Place;

import java.util.ArrayList;
import java.util.List;

/**
 * Google Maps SDK for Android renderer. Only created when the build has a Maps key
 * (BuildConfig.MAPS_ENABLED). Does not enable the my-location layer: the app never asks for
 * continuous location.
 */
public final class GoogleMapRenderer implements PlaceMapRenderer {

    private MapView mapView;
    private GoogleMap map;
    private List<Place> pending = new ArrayList<>();

    @Override
    public View attach(ViewGroup container, Bundle savedState) {
        mapView = new MapView(container.getContext());
        mapView.setContentDescription(container.getContext().getString(com.touchgrass.app.R.string.cd_places_map));
        container.addView(mapView, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        mapView.onCreate(savedState == null ? null : savedState.getBundle("map"));
        mapView.getMapAsync(googleMap -> {
            map = googleMap;
            map.getUiSettings().setMapToolbarEnabled(true);
            draw();
        });
        return mapView;
    }

    @Override
    public void show(List<Place> places) {
        pending = new ArrayList<>(places);
        draw();
    }

    private void draw() {
        if (map == null) return;
        map.clear();
        if (pending.isEmpty()) return;
        LatLngBounds.Builder bounds = new LatLngBounds.Builder();
        for (Place p : pending) {
            LatLng at = new LatLng(p.getLat(), p.getLng());
            map.addMarker(new MarkerOptions().position(at).title(p.getName()).snippet(p.getAddress()));
            bounds.include(at);
        }
        if (pending.size() == 1) {
            Place p = pending.get(0);
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(p.getLat(), p.getLng()), 14f));
        } else if (mapView.getWidth() > 0) {
            int pad = (int) (40 * mapView.getResources().getDisplayMetrics().density);
            map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), pad));
        } else {
            map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), 400, 400, 40));
        }
    }

    @Override public void onResume() { if (mapView != null) mapView.onResume(); }

    @Override public void onPause() { if (mapView != null) mapView.onPause(); }

    @Override public void onDestroy() { if (mapView != null) mapView.onDestroy(); }

    @Override public void onLowMemory() { if (mapView != null) mapView.onLowMemory(); }

    @Override public void onSaveInstanceState(Bundle out) {
        if (mapView == null) return;
        Bundle b = new Bundle();
        mapView.onSaveInstanceState(b);
        out.putBundle("map", b);
    }
}
