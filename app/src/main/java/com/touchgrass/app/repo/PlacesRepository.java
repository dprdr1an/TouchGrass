package com.touchgrass.app.repo;

import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.model.MapArea;
import com.touchgrass.app.model.PlacesResult;
import com.touchgrass.app.model.PlacesStatus;

/**
 * Nearby outdoor places through our backend (which holds the provider key). Results are shown,
 * never stored. Location is sent only for the request the user asked for. Blocking.
 */
public interface PlacesRepository {

    /** Whether the server has a places provider switched on. Checked before asking for location. */
    PlacesStatus status() throws ApiException;

    PlacesResult nearby(double lat, double lng, int radiusMeters) throws ApiException;

    /** Text search; lat/lng may be null (no location bias). */
    PlacesResult search(String query, Double lat, Double lng) throws ApiException;

    /** Places inside a visible map area ("Search this area"); query may be null. No device location needed. */
    PlacesResult area(MapArea area, String query) throws ApiException;
}
