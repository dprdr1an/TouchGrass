package com.touchgrass.app.map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import com.touchgrass.app.map.MapRenderers.Kind;

import org.junit.After;
import org.junit.Test;

public class MapRenderersTest {

    @After
    public void restore() {
        MapRenderers.setFactoryForTests(null);
    }

    @Test
    public void openStreetMapResultsUseTheFreeMapLibreMapWithoutAnyKey() {
        assertEquals(Kind.MAPLIBRE, MapRenderers.choose("osm", false));
        assertEquals(Kind.MAPLIBRE, MapRenderers.choose("osm", true));
    }

    @Test
    public void googleResultsAreOnlyEverDrawnOnAGoogleMap() {
        assertEquals(Kind.GOOGLE, MapRenderers.choose("google", true));
        // No Google map key: list only, never the OpenFreeMap map (Google's terms).
        assertEquals(Kind.NONE, MapRenderers.choose("google", false));
    }

    @Test
    public void unknownOrMissingProviderDefaultsToTheFreeMap() {
        assertEquals(Kind.MAPLIBRE, MapRenderers.choose(null, false));
        assertEquals(Kind.MAPLIBRE, MapRenderers.choose("fake", false));
    }

    @Test
    public void testFactoryReplacesTheRealMap() {
        Kind[] asked = new Kind[1];
        MapRenderers.setFactoryForTests(kind -> {
            asked[0] = kind;
            return null; // list-only screen
        });
        assertNull(MapRenderers.create("osm"));
        assertSame(Kind.MAPLIBRE, asked[0]);
    }
}
