package com.touchgrass.app.model;

/** A place from the configured provider (via our backend). Shown, never stored. */
public final class Place {

    private final String id;
    private final String name;
    private final String address;
    private final double lat;
    private final double lng;
    private final String mapsUrl;

    public Place(String id, String name, String address, double lat, double lng, String mapsUrl) {
        this.id = id;
        this.name = name;
        this.address = address;
        this.lat = lat;
        this.lng = lng;
        this.mapsUrl = mapsUrl;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    /** May be null. */
    public String getAddress() { return address; }
    public double getLat() { return lat; }
    public double getLng() { return lng; }
    /** Provider deep link, or null (the app then opens a generic geo: link). */
    public String getMapsUrl() { return mapsUrl; }
}
