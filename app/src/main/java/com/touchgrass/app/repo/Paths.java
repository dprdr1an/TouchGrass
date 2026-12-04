package com.touchgrass.app.repo;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/** Encodes server-issued ids before they go into a URL path. */
final class Paths {

    private Paths() { }

    static String segment(String id) {
        if (id == null || id.isEmpty()) throw new IllegalArgumentException("id is required");
        try {
            return URLEncoder.encode(id, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
