package com.touchgrass.app.model;

import java.util.List;

/** Place results plus the attribution the provider requires us to display. */
public final class PlacesResult {

    private final String attribution;
    private final List<Place> items;

    public PlacesResult(String attribution, List<Place> items) {
        this.attribution = attribution;
        this.items = items;
    }

    public String getAttribution() { return attribution; }
    public List<Place> getItems() { return items; }
}
