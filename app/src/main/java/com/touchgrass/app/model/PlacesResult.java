package com.touchgrass.app.model;

import java.util.List;

/** Place results plus the attribution the provider requires us to display. */
public final class PlacesResult {

    private final String attribution;
    private final String attributionUrl;
    private final List<Place> items;

    public PlacesResult(String attribution, List<Place> items) {
        this(attribution, null, items);
    }

    public PlacesResult(String attribution, String attributionUrl, List<Place> items) {
        this.attribution = attribution;
        this.attributionUrl = attributionUrl;
        this.items = items;
    }

    /** Licence/terms link for the attribution (e.g. openstreetmap.org/copyright), or null. */
    public String getAttributionUrl() { return attributionUrl; }

    public String getAttribution() { return attribution; }
    public List<Place> getItems() { return items; }
}
