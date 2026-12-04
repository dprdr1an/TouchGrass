package com.touchgrass.app.util;

import com.touchgrass.app.model.Place;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Locale;

/** Where tapping a place goes. Pure so it can be unit-tested. */
public final class PlaceLinks {

    private PlaceLinks() { }

    /**
     * Google's own place link when the result came from Google (only https links are trusted);
     * otherwise a geo: URI with the coordinates and name, which any installed maps app can open.
     * OpenStreetMap results use geo: too (their openstreetmap.org link is a web page, not navigation).
     */
    public static String uriFor(Place p) {
        String url = p.getMapsUrl();
        if (url != null && url.startsWith("https://") && !url.startsWith("https://www.openstreetmap.org/")) return url;
        String coords = String.format(Locale.US, "%.6f,%.6f", p.getLat(), p.getLng());
        return "geo:" + coords + "?q=" + coords + "(" + encode(p.getName()) + ")";
    }

    /**
     * Opens the user's own maps app on a search (used when this server can't search). Nothing is
     * sent to Touch Grass; the maps app decides how to use location.
     */
    public static String searchUri(String query) {
        String q = query == null || query.trim().isEmpty() ? "parks near me" : query.trim();
        return "geo:0,0?q=" + encode(q);
    }

    private static String encode(String s) {
        try {
            return URLEncoder.encode(s == null ? "" : s, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
