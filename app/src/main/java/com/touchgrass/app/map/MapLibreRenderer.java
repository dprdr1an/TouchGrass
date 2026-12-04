package com.touchgrass.app.map;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PointF;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import com.touchgrass.app.R;
import com.touchgrass.app.model.MapArea;
import com.touchgrass.app.model.Place;

import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;
import org.maplibre.android.maps.UiSettings;
import org.maplibre.android.style.expressions.Expression;
import org.maplibre.android.style.layers.CircleLayer;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.Point;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * MapLibre Native + OpenFreeMap tiles (no key, no billing). Markers are a GeoJSON source drawn by
 * a circle layer; the selected one is larger and orange. MapLibre's own attribution button stays
 * enabled, and the screen also keeps {@link #requiredAttribution()} visible over the map.
 *
 * Leak-safe: listeners only reference this renderer, and {@link #onDestroy()} drops the map,
 * style, view and screen listener.
 */
public final class MapLibreRenderer implements PlaceMapRenderer {

    private static final String SOURCE_ID = "tg-places";
    private static final String LAYER_ID = "tg-places-circles";
    private static final String KEY_STATE = "maplibre";
    private static final String PROP_ID = "id";
    private static final String PROP_SELECTED = "selected";

    private MapView mapView;
    private MapLibreMap map;
    private Style style;
    private Listener listener;
    private List<Place> places = Collections.emptyList();
    private String selectedId;
    private boolean pendingFit;
    private float touchSlopPx;
    private int fitPaddingPx;
    private int green;
    private int orange;
    private final MapLibreMap.OnCameraIdleListener idleListener = this::onCameraIdle;
    private final MapLibreMap.OnMapClickListener clickListener = this::onMapClick;

    @Override
    public View attach(ViewGroup container, Bundle savedState, Listener screenListener) {
        Context context = container.getContext();
        // Must run before the MapView is created. The application context avoids holding the Activity.
        MapLibre.getInstance(context.getApplicationContext());
        listener = screenListener;
        float density = context.getResources().getDisplayMetrics().density;
        touchSlopPx = 16 * density;
        fitPaddingPx = (int) (40 * density);
        green = context.getColor(R.color.green);
        orange = context.getColor(R.color.orange);

        mapView = new MapView(context);
        mapView.setContentDescription(context.getString(R.string.cd_places_map));
        container.addView(mapView, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        mapView.onCreate(savedState == null ? null : savedState.getBundle(KEY_STATE));
        mapView.getMapAsync(this::onMapReady);
        return mapView;
    }

    private void onMapReady(MapLibreMap ready) {
        if (mapView == null) return; // destroyed meanwhile
        map = ready;
        UiSettings ui = map.getUiSettings();
        ui.setAttributionEnabled(true);
        ui.setLogoEnabled(true);
        ui.setRotateGesturesEnabled(false);
        ui.setTiltGesturesEnabled(false);
        map.setCameraPosition(new CameraPosition.Builder()
                .target(new LatLng(MapConfig.DEFAULT_LAT, MapConfig.DEFAULT_LNG))
                .zoom(MapConfig.DEFAULT_ZOOM)
                .build());
        map.addOnCameraIdleListener(idleListener);
        map.addOnMapClickListener(clickListener);
        map.setStyle(new Style.Builder().fromUri(MapConfig.STYLE_URL), this::onStyleLoaded);
    }

    private void onStyleLoaded(Style loaded) {
        if (map == null) return;
        style = loaded;
        style.addSource(new GeoJsonSource(SOURCE_ID, FeatureCollection.fromFeatures(new ArrayList<Feature>())));
        Expression isSelected = Expression.eq(Expression.get(PROP_SELECTED), Expression.literal(true));
        style.addLayer(new CircleLayer(LAYER_ID, SOURCE_ID).withProperties(
                PropertyFactory.circleRadius(Expression.switchCase(isSelected, Expression.literal(11f), Expression.literal(8f))),
                PropertyFactory.circleColor(Expression.switchCase(isSelected, Expression.color(orange), Expression.color(green))),
                PropertyFactory.circleStrokeWidth(2.5f),
                PropertyFactory.circleStrokeColor(Color.WHITE)));
        render();
        if (pendingFit) fitToPlaces();
    }

    private void onCameraIdle() {
        if (listener != null) listener.onCameraIdle();
    }

    private boolean onMapClick(LatLng point) {
        if (map == null || style == null) return false;
        PointF screen = map.getProjection().toScreenLocation(point);
        RectF box = new RectF(screen.x - touchSlopPx, screen.y - touchSlopPx, screen.x + touchSlopPx, screen.y + touchSlopPx);
        List<Feature> hits = map.queryRenderedFeatures(box, LAYER_ID);
        if (hits.isEmpty()) return false;
        String id = hits.get(0).getStringProperty(PROP_ID);
        if (id != null && listener != null) listener.onMarkerSelected(id);
        return true;
    }

    @Override
    public void show(List<Place> results, boolean fitCamera) {
        places = new ArrayList<>(results);
        if (PlaceMarkers.indexOf(places, selectedId) < 0) selectedId = null;
        render();
        if (fitCamera) {
            if (style == null) pendingFit = true;
            else fitToPlaces();
        }
    }

    @Override
    public void select(String placeId) {
        selectedId = placeId;
        render();
        int i = PlaceMarkers.indexOf(places, placeId);
        if (map != null && i >= 0) {
            Place p = places.get(i);
            map.animateCamera(CameraUpdateFactory.newLatLng(new LatLng(p.getLat(), p.getLng())));
        }
    }

    @Override
    public void moveTo(double lat, double lng, double zoom) {
        if (map != null) map.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(lat, lng), zoom));
    }

    @Override
    public MapArea visibleArea() {
        if (map == null) return null;
        LatLngBounds b = map.getProjection().getVisibleRegion().latLngBounds;
        return new MapArea(b.getLatSouth(), b.getLonWest(), b.getLatNorth(), b.getLonEast());
    }

    @Override
    public String requiredAttribution() {
        return MapConfig.OPENFREEMAP_ATTRIBUTION;
    }

    private void render() {
        if (style == null) return;
        GeoJsonSource source = style.getSourceAs(SOURCE_ID);
        if (source == null) return;
        List<Feature> features = new ArrayList<>();
        for (PlaceMarkers.Marker m : PlaceMarkers.markers(places, selectedId)) {
            Feature f = Feature.fromGeometry(Point.fromLngLat(m.lng, m.lat));
            f.addStringProperty(PROP_ID, m.id);
            f.addBooleanProperty(PROP_SELECTED, m.selected);
            features.add(f);
        }
        source.setGeoJson(FeatureCollection.fromFeatures(features));
    }

    private void fitToPlaces() {
        pendingFit = false;
        if (map == null || places.isEmpty()) return;
        MapArea box = PlaceMarkers.bounds(places);
        if (box == null) {
            Place p = places.get(0);
            moveTo(p.getLat(), p.getLng(), MapConfig.PLACE_ZOOM);
            return;
        }
        LatLngBounds bounds = new LatLngBounds.Builder()
                .include(new LatLng(box.south, box.west))
                .include(new LatLng(box.north, box.east))
                .build();
        map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, fitPaddingPx));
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
            map.removeOnCameraIdleListener(idleListener);
            map.removeOnMapClickListener(clickListener);
        }
        if (mapView != null) mapView.onDestroy();
        mapView = null;
        map = null;
        style = null;
        listener = null;
    }
}
