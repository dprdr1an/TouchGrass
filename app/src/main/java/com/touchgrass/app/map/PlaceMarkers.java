package com.touchgrass.app.map;

import com.touchgrass.app.model.MapArea;
import com.touchgrass.app.model.Place;

import java.util.ArrayList;
import java.util.List;

/** Turns results into marker descriptions. Pure Java so it can be unit-tested without a map. */
public final class PlaceMarkers {

    /** One marker: where, which place, and whether it is the selected one. */
    public static final class Marker {
        public final String id;
        public final String title;
        public final double lat;
        public final double lng;
        public final boolean selected;

        Marker(String id, String title, double lat, double lng, boolean selected) {
            this.id = id;
            this.title = title;
            this.lat = lat;
            this.lng = lng;
            this.selected = selected;
        }
    }

    private PlaceMarkers() { }

    /** Skips places with impossible coordinates; the selected marker is listed last (drawn on top). */
    public static List<Marker> markers(List<Place> places, String selectedId) {
        List<Marker> out = new ArrayList<>();
        Marker selected = null;
        for (Place p : places) {
            if (!valid(p.getLat(), p.getLng())) continue;
            boolean isSelected = p.getId().equals(selectedId);
            Marker m = new Marker(p.getId(), p.getName(), p.getLat(), p.getLng(), isSelected);
            if (isSelected) selected = m;
            else out.add(m);
        }
        if (selected != null) out.add(selected);
        return out;
    }

    /** Bounding box around the valid places, or null when there are fewer than two distinct points. */
    public static MapArea bounds(List<Place> places) {
        double s = 90, w = 180, n = -90, e = -180;
        int count = 0;
        for (Place p : places) {
            if (!valid(p.getLat(), p.getLng())) continue;
            s = Math.min(s, p.getLat());
            n = Math.max(n, p.getLat());
            w = Math.min(w, p.getLng());
            e = Math.max(e, p.getLng());
            count++;
        }
        if (count < 2 || s == n && w == e) return null;
        return new MapArea(s, w, n, e);
    }

    /** Index of the place with this id, or -1. */
    public static int indexOf(List<Place> places, String id) {
        if (id == null) return -1;
        for (int i = 0; i < places.size(); i++) if (id.equals(places.get(i).getId())) return i;
        return -1;
    }

    private static boolean valid(double lat, double lng) {
        return !Double.isNaN(lat) && !Double.isNaN(lng) && Math.abs(lat) <= 90 && Math.abs(lng) <= 180;
    }
}
