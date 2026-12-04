package com.touchgrass.app.repo;

import com.touchgrass.app.api.ApiClient;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.api.JsonMapper;
import com.touchgrass.app.model.MapArea;
import com.touchgrass.app.model.PlacesResult;
import com.touchgrass.app.model.PlacesStatus;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class RemotePlacesRepository implements PlacesRepository {

    private final ApiClient api;

    public RemotePlacesRepository(ApiClient api) {
        this.api = api;
    }

    @Override
    public PlacesStatus status() throws ApiException {
        return JsonMapper.placesStatus(api.get("api/v1/places/status", ApiClient.Auth.REQUIRED));
    }

    @Override
    public PlacesResult nearby(double lat, double lng, int radiusMeters) throws ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("lat", coord(lat));
        q.put("lng", coord(lng));
        q.put("radius", String.valueOf(radiusMeters));
        return JsonMapper.places(api.get(ApiClient.withQuery("api/v1/places/nearby", q), ApiClient.Auth.REQUIRED));
    }

    @Override
    public PlacesResult search(String query, Double lat, Double lng) throws ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("q", query);
        q.put("lat", lat == null ? null : coord(lat));
        q.put("lng", lng == null ? null : coord(lng));
        return JsonMapper.places(api.get(ApiClient.withQuery("api/v1/places/search", q), ApiClient.Auth.REQUIRED));
    }

    /** 4 decimals (~11 m) is plenty for "nearby" and avoids sending more precision than needed. */
    static String coord(double v) {
        return String.format(Locale.US, "%.4f", v);
    }

    @Override
    public PlacesResult area(MapArea area, String query) throws ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("south", MapArea.coord(area.south));
        q.put("west", MapArea.coord(area.west));
        q.put("north", MapArea.coord(area.north));
        q.put("east", MapArea.coord(area.east));
        q.put("q", query == null || query.trim().isEmpty() ? null : query.trim());
        return JsonMapper.places(api.get(ApiClient.withQuery("api/v1/places/area", q), ApiClient.Auth.REQUIRED));
    }
}
