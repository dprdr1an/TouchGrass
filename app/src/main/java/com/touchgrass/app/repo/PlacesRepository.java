package com.touchgrass.app.repo;

import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.model.PlacesResult;

/**
 * Nearby outdoor places through our backend (which holds the provider key). Results are shown,
 * never stored. Location is sent only for the request the user asked for. Blocking.
 */
public interface PlacesRepository {

    PlacesResult nearby(double lat, double lng, int radiusMeters) throws ApiException;

    /** Text search; lat/lng may be null (no location bias). */
    PlacesResult search(String query, Double lat, Double lng) throws ApiException;
}
