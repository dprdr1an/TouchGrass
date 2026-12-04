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
import com.touchgrass.app.map.MapRenderers;
import com.touchgrass.app.map.PlaceMapRenderer;
import com.touchgrass.app.model.Place;
import com.touchgrass.app.model.PlacesResult;
import com.touchgrass.app.util.ErrorMessages;
import com.touchgrass.app.util.PlaceLinks;

/**
 * Find parks and trails. A convenience only: it does not change quest check-ins (still honor
 * system). Location is requested only when the user taps "Use my location", used once for that
 * search, kept only in memory while this screen is open, and never saved.
 */
public class NearbyPlacesActivity extends AppCompatActivity implements PlaceAdapter.Listener {

    static final int REQUEST_LOCATION = 41;
    static final String LOCATION_UNAVAILABLE = "LOCATION_UNAVAILABLE";
    private static final int RADIUS_METERS = 5000;
    private static final long LOCATION_TIMEOUT_MS = 10_000;

    private final TaskScope tasks = new TaskScope();
    private PlaceAdapter adapter;
    private StateView state;
    private EditText input;
    private PlaceMapRenderer map;
    private Task current;
    private boolean busy;
    /** The last fix, for biasing text search. In memory only; gone when the screen closes. */
    private LocationSource.Fix lastFix;

    public static Intent intent(Context context) {
        return new Intent(context, NearbyPlacesActivity.class);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nearby_places);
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

        adapter = new PlaceAdapter(this);
        RecyclerView rv = findViewById(R.id.rv_places);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);
        state = new StateView(findViewById(R.id.state_root), rv);
        state.showEmpty(getString(R.string.places_intro));

        map = MapRenderers.create();
        if (map != null) map.attach(findViewById(R.id.fl_map), savedInstanceState);
    }

    @Override protected void onResume() {
        super.onResume();
        if (map != null) map.onResume();
    }

    @Override protected void onPause() {
        if (map != null) map.onPause();
        super.onPause();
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
        lastFix = null;
        super.onDestroy();
    }

    // ----- manual search (always available) -----

    private void search() {
        if (busy) return;
        String q = input.getText().toString().trim();
        if (q.length() < 2) {
            input.setError(getString(R.string.places_query_short));
            return;
        }
        hideKeyboard();
        AppContainer c = TouchGrassApp.container(this);
        LocationSource.Fix bias = lastFix;
        run(() -> c.places.search(q, bias == null ? null : bias.lat, bias == null ? null : bias.lng), this::search);
    }

    // ----- "Use my location": permission only on tap, one fix, no tracking -----

    private void useMyLocation() {
        if (busy) return;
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
                throw new ApiException(0, LOCATION_UNAVAILABLE, getString(R.string.places_location_unavailable), null, null);
            }
            lastFix = fix;
            return c.places.nearby(fix.lat, fix.lng, RADIUS_METERS);
        }, this::fetchNearby);
    }

    // ----- shared request handling -----

    private void run(Tasks.Work<PlacesResult> work, Runnable retry) {
        if (current != null) current.cancel();
        setBusy(true);
        state.showLoading();
        current = tasks.add(Tasks.run(work, new Tasks.Callback<PlacesResult>() {
            @Override public void onSuccess(PlacesResult result) {
                setBusy(false);
                showResults(result);
            }

            @Override public void onError(ApiException error) {
                setBusy(false);
                if (error.isUnauthorized()) return;
                showFailure(error, retry);
            }
        }));
    }

    private void showResults(PlacesResult result) {
        adapter.setItems(result.getItems());
        TextView attribution = findViewById(R.id.tv_attribution);
        attribution.setText(result.getAttribution());
        attribution.setVisibility(View.VISIBLE);
        if (result.getItems().isEmpty()) {
            state.showEmpty(getString(R.string.places_empty));
        } else {
            state.showContent();
        }
        if (map != null) {
            findViewById(R.id.fl_map).setVisibility(result.getItems().isEmpty() ? View.GONE : View.VISIBLE);
            map.show(result.getItems());
        }
    }

    private void showFailure(ApiException error, Runnable retry) {
        String code = error.getCode();
        if ("PLACES_DISABLED".equals(code)) {
            state.showEmpty(getString(R.string.places_disabled));
        } else if (LOCATION_UNAVAILABLE.equals(code)) {
            state.showError(getString(R.string.places_location_unavailable), retry);
        } else if (error.getStatus() == 429) {
            state.showError(getString(R.string.places_rate_limited), retry);
        } else {
            state.showError(ErrorMessages.of(this, error), retry);
        }
        if (map != null) findViewById(R.id.fl_map).setVisibility(View.GONE);
    }

    private void setBusy(boolean value) {
        busy = value;
        for (int id : new int[]{R.id.btn_place_search, R.id.btn_use_location}) {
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

    private void hideKeyboard() {
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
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
