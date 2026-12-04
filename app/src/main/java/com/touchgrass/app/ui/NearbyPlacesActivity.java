package com.touchgrass.app.ui;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.touchgrass.app.AppContainer;
import com.touchgrass.app.R;
import com.touchgrass.app.TouchGrassApp;
import com.touchgrass.app.adapter.PlaceAdapter;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.async.Task;
import com.touchgrass.app.async.TaskScope;
import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.location.LocationSource;
import com.touchgrass.app.location.PermissionFlow;
import com.touchgrass.app.map.MapConfig;
import com.touchgrass.app.map.MapRenderers;
import com.touchgrass.app.map.PlaceMapRenderer;
import com.touchgrass.app.map.PlaceMarkers;
import com.touchgrass.app.model.MapArea;
import com.touchgrass.app.model.Place;
import com.touchgrass.app.model.PlacesResult;
import com.touchgrass.app.model.PlacesStatus;
import com.touchgrass.app.util.ErrorMessages;
import com.touchgrass.app.util.PlaceLinks;
import com.touchgrass.app.util.PlacesErrors;

import java.util.Collections;
import java.util.List;

/**
 * Find parks, trails and other outdoor spots. A convenience only: it does not change quest
 * check-ins (still honor system).
 *
 * <p>With the OpenStreetMap provider the screen shows a MapLibre map with OpenFreeMap tiles; with
 * Google it shows a Google map only when this build has a Maps key (Google results may only be
 * drawn on a Google map), otherwise a list. "Search this area" searches the visible map area and
 * needs no location permission.
 *
 * <p>Location is requested only when the user taps "Use my location", fetched once (approximate,
 * foreground), kept only in memory while this screen is open, and never saved or tracked.
 * Failed searches are never retried automatically: the user taps "Try again".
 */
public class NearbyPlacesActivity extends AppCompatActivity
        implements PlaceAdapter.Listener, PlaceMapRenderer.Listener {

    static final int REQUEST_LOCATION = 41;
    private static final int RADIUS_METERS = 5000;
    private static final long LOCATION_TIMEOUT_MS = 10_000;

    /** What a request was, which decides how the map camera reacts to its results. */
    private enum Mode { NEARBY, AREA, TEXT }

    private final TaskScope tasks = new TaskScope();
    private PlaceAdapter adapter;
    private RecyclerView list;
    private StateView state;
    private EditText input;
    private View mapSection;
    private TextView searchAreaButton;
    private PlaceMapRenderer map;
    /** Map state from a previous instance, handed to the renderer when it attaches. */
    private Bundle savedMapState;
    private boolean started;
    private boolean resumed;
    private Task current;
    private boolean busy;
    /**
     * False when this server can't search (provider off or misconfigured). Search then opens the
     * user's own maps app, and "Use my location" is hidden so we never ask for a permission we
     * can't use.
     */
    private boolean serverSearch = true;
    /** The provider only searches within an area (OpenStreetMap/Overpass: no global name search). */
    private boolean requiresArea;
    /** The area of the last search, so "Search this area" only reappears after the map moves. */
    private MapArea lastSearchedArea;
    /** After fitting the camera to results, treat the next idle position as already searched. */
    private boolean recordNextIdle;
    /** The last fix, for biasing text search. In memory only; gone when the screen closes. */
    private volatile LocationSource.Fix lastFix;

    public static Intent intent(Context context) {
        return new Intent(context, NearbyPlacesActivity.class);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nearby_places);
        savedMapState = savedInstanceState;
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        input = findViewById(R.id.et_place_search);
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                search();
                return true;
            }
            return false;
        });
        findViewById(R.id.btn_place_search).setOnClickListener(v -> search());
        findViewById(R.id.btn_use_location).setOnClickListener(v -> useMyLocation());
        mapSection = findViewById(R.id.map_section);
        searchAreaButton = findViewById(R.id.btn_search_area);
        searchAreaButton.setOnClickListener(v -> searchArea());

        adapter = new PlaceAdapter(this);
        list = findViewById(R.id.rv_places);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        state = new StateView(findViewById(R.id.state_root), list);
        loadStatus();
    }

    // ----- is place search available on this server, and which map may we draw? -----

    private void loadStatus() {
        setBusy(true);
        state.showLoading();
        AppContainer c = TouchGrassApp.container(this);
        current = tasks.add(Tasks.run(c.places::status, new Tasks.Callback<PlacesStatus>() {
            @Override public void onSuccess(PlacesStatus status) {
                setBusy(false);
                if (status.isEnabled()) {
                    requiresArea = status.requiresArea();
                    setServerSearch(true);
                    attachMap(status.getProvider());
                    showIntro();
                } else {
                    showServerUnavailable(status.isMisconfigured()
                            ? PlacesErrors.Kind.MISCONFIGURED : PlacesErrors.Kind.DISABLED);
                }
            }

            @Override public void onError(ApiException error) {
                setBusy(false);
                if (error.isUnauthorized()) return;
                if (error.getStatus() == 404) {
                    // An older server without /places/status (and without area search): list only.
                    setServerSearch(true);
                    showIntro();
                    return;
                }
                showFailure(error, NearbyPlacesActivity.this::loadStatus);
            }
        }));
    }

    private void showIntro() {
        state.showEmpty(getString(map != null ? R.string.places_intro_area : R.string.places_intro));
    }

    /** Creates the map allowed for this provider, if any, and catches it up with our lifecycle. */
    private void attachMap(String provider) {
        if (map != null) return;
        map = MapRenderers.create(provider);
        if (map == null) return; // list only (e.g. Google results without a Google Maps key)
        map.attach(findViewById(R.id.fl_map), savedMapState, this);
        savedMapState = null;
        if (started) map.onStart();
        if (resumed) map.onResume();
        mapSection.setVisibility(View.VISIBLE);
        searchAreaButton.setVisibility(View.VISIBLE);
        input.setHint(R.string.places_search_hint_area);

        TextView credits = findViewById(R.id.tv_map_attribution);
        String text = map.requiredAttribution();
        if (text == null) {
            credits.setVisibility(View.GONE); // the map draws its provider's credits itself
        } else {
            credits.setText(text);
            credits.setContentDescription(getString(R.string.cd_map_attribution, text));
            credits.setOnClickListener(v -> openUrl(MapConfig.ATTRIBUTION_URL));
            credits.setVisibility(View.VISIBLE);
        }
    }

    private void setServerSearch(boolean available) {
        serverSearch = available;
        findViewById(R.id.btn_use_location).setVisibility(available ? View.VISIBLE : View.GONE);
        if (!available) hidePermissionCard();
        input.setHint(!available ? R.string.places_search_hint_maps
                : map != null ? R.string.places_search_hint_area : R.string.places_search_hint);
    }

    private void showServerUnavailable(PlacesErrors.Kind kind) {
        setServerSearch(false);
        adapter.setItems(Collections.<Place>emptyList());
        findViewById(R.id.tv_attribution).setVisibility(View.GONE);
        mapSection.setVisibility(View.GONE);
        String text = getString(kind == PlacesErrors.Kind.MISCONFIGURED ? R.string.places_misconfigured : R.string.places_disabled);
        state.showMessage(text, getString(R.string.places_search_in_maps), this::openMapsSearch);
    }

    private void openMapsSearch() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PlaceLinks.searchUri(input.getText().toString()))));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.places_no_maps_app, Toast.LENGTH_LONG).show();
        }
    }

    // ----- lifecycle: forwarded to the map, which may attach after these have run -----

    @Override protected void onStart() {
        super.onStart();
        started = true;
        if (map != null) map.onStart();
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (map != null) map.onResume();
    }

    @Override protected void onPause() {
        resumed = false;
        if (map != null) map.onPause();
        super.onPause();
    }

    @Override protected void onStop() {
        started = false;
        if (map != null) map.onStop();
        super.onStop();
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (map != null) map.onSaveInstanceState(outState);
    }

    @Override public void onLowMemory() {
        super.onLowMemory();
        if (map != null) map.onLowMemory();
    }

    @Override protected void onDestroy() {
        tasks.cancelAll();
        if (map != null) map.onDestroy();
        map = null;
        lastFix = null;
        super.onDestroy();
    }

    // ----- map callbacks -----

    @Override
    public void onCameraIdle() {
        if (map == null || !serverSearch) return;
        MapArea now = map.visibleArea();
        if (now == null) return;
        if (recordNextIdle) {
            recordNextIdle = false;
            lastSearchedArea = now;
            searchAreaButton.setVisibility(View.GONE);
            return;
        }
        if (lastSearchedArea == null || now.differsNoticeablyFrom(lastSearchedArea)) {
            searchAreaButton.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onMarkerSelected(String placeId) {
        List<Place> items = adapter.getItems();
        int i = PlaceMarkers.indexOf(items, placeId);
        if (i >= 0) onSelect(items.get(i));
    }

    // ----- "Search this area": the visible map area, no location needed -----

    private void searchArea() {
        if (busy || map == null || !serverSearch) return;
        MapArea area = map.visibleArea();
        if (area == null) return; // map still loading
        if (!area.isSearchable()) {
            Toast.makeText(this, R.string.places_zoom_in, Toast.LENGTH_LONG).show();
            return;
        }
        String q = input.getText().toString().trim();
        if (q.length() == 1) {
            input.setError(getString(R.string.places_query_short));
            return;
        }
        String name = q.isEmpty() ? null : q;
        hideKeyboard();
        lastSearchedArea = area;
        searchAreaButton.setVisibility(View.GONE);
        AppContainer c = TouchGrassApp.container(this);
        run(() -> c.places.area(area, name), this::searchArea, Mode.AREA);
    }

    // ----- text search -----

    private void search() {
        if (busy) return;
        String q = input.getText().toString().trim();
        if (!serverSearch) {
            hideKeyboard();
            openMapsSearch();
            return;
        }
        MapArea area = map == null ? null : map.visibleArea();
        if (area != null && (area.isSearchable() || q.isEmpty())) {
            // With a map, a name search looks within what's on screen.
            searchArea();
            return;
        }
        if (q.length() < 2) {
            input.setError(getString(R.string.places_query_short));
            return;
        }
        LocationSource.Fix bias = lastFix;
        if (requiresArea && bias == null && area == null) {
            // OpenStreetMap search can't look up names worldwide; it needs an area.
            state.showEmpty(getString(R.string.places_area_required));
            return;
        }
        if (requiresArea && bias == null) {
            Toast.makeText(this, R.string.places_zoom_in, Toast.LENGTH_LONG).show();
            return;
        }
        hideKeyboard();
        AppContainer c = TouchGrassApp.container(this);
        Double lat = bias != null ? Double.valueOf(bias.lat) : area != null ? Double.valueOf(area.centerLat()) : null;
        Double lng = bias != null ? Double.valueOf(bias.lng) : area != null ? Double.valueOf(area.centerLng()) : null;
        run(() -> c.places.search(q, lat, lng), this::search, Mode.TEXT);
    }

    // ----- "Use my location": permission only on tap, one fix, no tracking -----

    private void useMyLocation() {
        if (busy || !serverSearch) return;
        AppContainer c = TouchGrassApp.container(this);
        if (c.location.hasPermission()) {
            hidePermissionCard();
            fetchNearby();
        } else {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, REQUEST_LOCATION);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_LOCATION) return;
        boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        onPermissionOutcome(PermissionFlow.afterRequest(granted,
                shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION)));
    }

    /** Package-visible so instrumented tests can drive the denied paths without a system dialog. */
    void onPermissionOutcome(PermissionFlow.Outcome outcome) {
        switch (outcome) {
            case GRANTED:
                hidePermissionCard();
                fetchNearby();
                break;
            case DENIED:
                showPermissionCard(getString(R.string.places_permission_denied), getString(R.string.try_again),
                        () -> requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, REQUEST_LOCATION));
                break;
            case PERMANENTLY_DENIED:
                showPermissionCard(getString(R.string.places_permission_blocked), getString(R.string.places_open_settings),
                        this::openAppSettings);
                break;
        }
    }

    private void fetchNearby() {
        AppContainer c = TouchGrassApp.container(this);
        run(() -> {
            LocationSource.Fix fix = c.location.currentLocation(LOCATION_TIMEOUT_MS);
            if (fix == null) {
                throw new ApiException(0, PlacesErrors.LOCATION_UNAVAILABLE,
                        getString(R.string.places_location_unavailable), null, null);
            }
            lastFix = fix;
            return c.places.nearby(fix.lat, fix.lng, RADIUS_METERS);
        }, this::fetchNearby, Mode.NEARBY);
    }

    // ----- shared request handling -----

    private void run(Tasks.Work<PlacesResult> work, Runnable retry, Mode mode) {
        if (current != null) current.cancel();
        setBusy(true);
        state.showLoading();
        current = tasks.add(Tasks.run(work, new Tasks.Callback<PlacesResult>() {
            @Override public void onSuccess(PlacesResult result) {
                setBusy(false);
                showResults(result, mode);
            }

            @Override public void onError(ApiException error) {
                setBusy(false);
                if (error.isUnauthorized()) return;
                showFailure(error, retry);
            }
        }));
    }

    private void showResults(PlacesResult result, Mode mode) {
        List<Place> items = result.getItems();
        adapter.setItems(items);
        showResultsAttribution(result);
        if (items.isEmpty()) {
            state.showEmpty(getString(R.string.places_empty));
        } else {
            state.showContent();
            list.scrollToPosition(0);
        }
        if (map == null) return;
        LocationSource.Fix fix = lastFix;
        if (mode == Mode.AREA) {
            map.show(items, false); // the user chose this view; don't move it
        } else if (items.isEmpty() && mode == Mode.NEARBY && fix != null) {
            map.show(items, false);
            recordNextIdle = true;
            map.moveTo(fix.lat, fix.lng, MapConfig.PLACE_ZOOM);
        } else {
            map.show(items, !items.isEmpty());
            recordNextIdle = !items.isEmpty();
        }
    }

    private void showResultsAttribution(PlacesResult result) {
        TextView attribution = findViewById(R.id.tv_attribution);
        String text = result.getAttribution();
        if (text == null || text.isEmpty()) {
            attribution.setVisibility(View.GONE);
            return;
        }
        attribution.setText(text);
        attribution.setVisibility(View.VISIBLE);
        String url = result.getAttributionUrl();
        if (url != null && url.startsWith("https://")) {
            attribution.setContentDescription(getString(R.string.cd_results_attribution, text));
            attribution.setOnClickListener(v -> openUrl(url));
            attribution.setClickable(true);
        } else {
            attribution.setContentDescription(null);
            attribution.setOnClickListener(null);
            attribution.setClickable(false);
        }
    }

    private void showFailure(ApiException error, Runnable retry) {
        PlacesErrors.Kind kind = PlacesErrors.kind(error);
        if (PlacesErrors.serverUnavailable(kind)) {
            showServerUnavailable(kind);
            return;
        }
        adapter.setItems(Collections.<Place>emptyList());
        if (map != null) {
            map.show(Collections.<Place>emptyList(), false);
            // Let the user search again from wherever the map is now.
            lastSearchedArea = null;
            searchAreaButton.setVisibility(View.VISIBLE);
        }
        // Every retry below is a button the user taps; nothing retries on its own.
        switch (kind) {
            case LOCATION_UNAVAILABLE:
                state.showError(getString(R.string.places_location_unavailable), retry);
                break;
            case RATE_LIMITED:
                state.showError(getString(R.string.places_rate_limited), retry);
                break;
            case BUSY:
                state.showError(getString(R.string.places_busy), retry);
                break;
            case TIMEOUT:
                state.showError(getString(R.string.places_timeout), retry);
                break;
            case AREA_TOO_LARGE:
                state.showEmpty(getString(R.string.places_area_too_large));
                break;
            case AREA_REQUIRED:
                state.showEmpty(getString(R.string.places_area_required));
                break;
            case UPSTREAM:
                state.showError(getString(R.string.places_upstream), retry);
                break;
            case NETWORK:
                state.showError(getString(R.string.error_network), retry);
                break;
            default:
                state.showError(ErrorMessages.of(this, error), retry);
                break;
        }
    }

    private void setBusy(boolean value) {
        busy = value;
        for (int id : new int[]{R.id.btn_place_search, R.id.btn_use_location, R.id.btn_search_area}) {
            View v = findViewById(id);
            v.setEnabled(!value);
            v.setAlpha(value ? 0.6f : 1f);
        }
    }

    private void showPermissionCard(String message, String action, Runnable onAction) {
        findViewById(R.id.card_permission).setVisibility(View.VISIBLE);
        ((TextView) findViewById(R.id.tv_permission_message)).setText(message);
        TextView button = findViewById(R.id.btn_permission_action);
        button.setText(action);
        button.setOnClickListener(v -> onAction.run());
        input.requestFocus();
    }

    private void hidePermissionCard() {
        findViewById(R.id.card_permission).setVisibility(View.GONE);
    }

    private void openAppSettings() {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null));
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.places_open_settings_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.places_no_browser, Toast.LENGTH_LONG).show();
        }
    }

    private void hideKeyboard() {
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
    }

    // ----- result list -----

    /** Highlights the place in the list and on the map, centres the map on it and announces it. */
    @Override
    public void onSelect(Place place) {
        int position = adapter.setSelected(place.getId());
        if (position >= 0) list.scrollToPosition(position);
        if (map != null) map.select(place.getId());
        String address = place.getAddress() == null ? "" : place.getAddress();
        list.announceForAccessibility(getString(R.string.places_selected, place.getName(), address));
    }

    @Override
    public void onOpen(Place place) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PlaceLinks.uriFor(place))));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.places_no_maps_app, Toast.LENGTH_LONG).show();
        }
    }
}
