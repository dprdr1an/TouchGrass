package com.touchgrass.app.util;

import com.touchgrass.app.model.Place;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Locale;

/** Where tapping a place goes. Pure so it can be unit-tested. */
public final class PlaceLinks {

    private PlaceLinks() { }

    /**
     * The provider's own link when it gave one (only https links are trusted), otherwise a
     * geo: URI that any installed maps app can open.
     */
    public static String uriFor(Place p) {
        String url = p.getMapsUrl();
        if (url != null && url.startsWith("https://")) return url;
        String coords = String.format(Locale.US, "%.6f,%.6f", p.getLat(), p.getLng());
        return "geo:" + coords + "?q=" + coords + "(" + encode(p.getName()) + ")";
    }

    private static String encode(String s) {
        try {
            return URLEncoder.encode(s == null ? "" : s, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
