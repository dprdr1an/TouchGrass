package com.touchgrass.app.map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.touchgrass.app.model.MapArea;
import com.touchgrass.app.model.Place;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class PlaceMarkersTest {

    private static final List<Place> PLACES = Arrays.asList(
            new Place("osm:way/1", "Rizal Park", "Ermita", 14.5826, 120.9787, null),
            new Place("osm:node/2", "Paco Park", null, 14.5807, 120.9886, null),
            new Place("osm:relation/3", "Arroceros Forest Park", null, 14.5948, 120.9817, null));

    @Test
    public void oneMarkerPerResultWithIdTitleAndPosition() {
        List<PlaceMarkers.Marker> m = PlaceMarkers.markers(PLACES, null);
        assertEquals(3, m.size());
        assertEquals("osm:way/1", m.get(0).id);
        assertEquals("Rizal Park", m.get(0).title);
        assertEquals(14.5826, m.get(0).lat, 1e-9);
        assertEquals(120.9787, m.get(0).lng, 1e-9);
        for (PlaceMarkers.Marker x : m) assertFalse(x.selected);
    }

    @Test
    public void selectedMarkerIsFlaggedAndDrawnLastSoItIsOnTop() {
        List<PlaceMarkers.Marker> m = PlaceMarkers.markers(PLACES, "osm:node/2");
        assertEquals(3, m.size());
        assertEquals("osm:node/2", m.get(2).id);
        assertTrue(m.get(2).selected);
        assertFalse(m.get(0).selected);
        assertFalse(m.get(1).selected);
    }

    @Test
    public void unknownSelectionSelectsNothing() {
        for (PlaceMarkers.Marker x : PlaceMarkers.markers(PLACES, "missing")) assertFalse(x.selected);
    }

    @Test
    public void boundsCoverAllResults() {
        MapArea b = PlaceMarkers.bounds(PLACES);
        assertEquals(14.5807, b.south, 1e-9);
        assertEquals(14.5948, b.north, 1e-9);
        assertEquals(120.9787, b.west, 1e-9);
        assertEquals(120.9886, b.east, 1e-9);
    }

    @Test
    public void boundsNeedTwoDistinctPoints() {
        assertNull(PlaceMarkers.bounds(Collections.<Place>emptyList()));
        assertNull(PlaceMarkers.bounds(PLACES.subList(0, 1)));
        Place same = new Place("x", "Same spot", null, 14.5826, 120.9787, null);
        assertNull(PlaceMarkers.bounds(Arrays.asList(PLACES.get(0), same)));
    }

    @Test
    public void indexOfFindsResultsByIdForMarkerTaps() {
        assertEquals(2, PlaceMarkers.indexOf(PLACES, "osm:relation/3"));
        assertEquals(-1, PlaceMarkers.indexOf(PLACES, "nope"));
        assertEquals(-1, PlaceMarkers.indexOf(PLACES, null));
    }
}
