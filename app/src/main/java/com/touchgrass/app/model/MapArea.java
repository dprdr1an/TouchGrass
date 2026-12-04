package com.touchgrass.app.model;

import java.util.Locale;

/**
 * A rectangular map area (the visible viewport), in degrees. Used for "Search this area", which
 * works without the device's location.
 */
public final class MapArea {

    /** Largest box the server accepts on each side (keep in sync with MAX_AREA_SPAN_DEGREES). */
    public static final double MAX_SPAN_DEGREES = 0.25;

    public final double south;
    public final double west;
    public final double north;
    public final double east;

    public MapArea(double south, double west, double north, double east) {
        this.south = south;
        this.west = west;
        this.north = north;
        this.east = east;
    }

    public double centerLat() {
        return (south + north) / 2.0;
    }

    public double centerLng() {
        return (west + east) / 2.0;
    }

    /** False when the box is inverted, crosses the antimeridian or has invalid coordinates. */
    public boolean isValid() {
        return south < north && west < east
                && south >= -90 && north <= 90 && west >= -180 && east <= 180;
    }

    /** True when the server will accept this area (valid and small enough). */
    public boolean isSearchable() {
        return isValid() && north - south <= MAX_SPAN_DEGREES && east - west <= MAX_SPAN_DEGREES;
    }

    /** True when the two areas differ by more than a small fraction of their size (camera moved). */
    public boolean differsNoticeablyFrom(MapArea other) {
        if (other == null) return true;
        double tolLat = (north - south) * 0.1;
        double tolLng = (east - west) * 0.1;
        return Math.abs(south - other.south) > tolLat || Math.abs(north - other.north) > tolLat
                || Math.abs(west - other.west) > tolLng || Math.abs(east - other.east) > tolLng;
    }

    /** 4 decimals (~11 m) is plenty and avoids sending more precision than needed. */
    public static String coord(double v) {
        return String.format(Locale.US, "%.4f", v);
    }
}
