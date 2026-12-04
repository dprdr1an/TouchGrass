package com.touchgrass.app.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MapAreaTest {

    @Test
    public void cityBlockToNeighbourhoodIsSearchable() {
        MapArea a = new MapArea(14.55, 120.97, 14.60, 121.02);
        assertTrue(a.isValid());
        assertTrue(a.isSearchable());
        assertEquals(14.575, a.centerLat(), 1e-9);
        assertEquals(120.995, a.centerLng(), 1e-9);
    }

    @Test
    public void tooBigInvertedOrOutOfRangeAreasAreRejected() {
        assertFalse(new MapArea(14.0, 120.0, 15.0, 121.0).isSearchable()); // zoomed out too far
        assertTrue(new MapArea(14.0, 120.0, 15.0, 121.0).isValid());
        assertFalse(new MapArea(14.6, 120.97, 14.55, 121.02).isValid()); // inverted
        assertFalse(new MapArea(14.55, 179.9, 14.6, -179.9).isValid()); // crosses the antimeridian
        assertFalse(new MapArea(-91, 0, -89, 1).isValid());
        assertFalse(new MapArea(1, 2, 1, 3).isSearchable()); // zero height
    }

    @Test
    public void smallCameraJitterDoesNotCountAsMoving() {
        MapArea a = new MapArea(14.55, 120.97, 14.60, 121.02);
        assertFalse(a.differsNoticeablyFrom(new MapArea(14.551, 120.971, 14.601, 121.021)));
        assertTrue(a.differsNoticeablyFrom(new MapArea(14.58, 120.97, 14.63, 121.02)));
        assertTrue(a.differsNoticeablyFrom(null));
    }

    @Test
    public void coordinatesAreSentWithFourDecimals() {
        assertEquals("14.5995", MapArea.coord(14.599512345));
        assertEquals("-0.1000", MapArea.coord(-0.1));
    }
}
