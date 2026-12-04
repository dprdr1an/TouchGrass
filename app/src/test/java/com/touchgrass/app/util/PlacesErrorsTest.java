package com.touchgrass.app.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.util.PlacesErrors.Kind;

import org.junit.Test;

public class PlacesErrorsTest {

    private static ApiException e(int status, String code) {
        return new ApiException(status, code, "msg", null, "r1");
    }

    @Test
    public void classifiesEachServerState() {
        assertEquals(Kind.DISABLED, PlacesErrors.kind(e(503, "PLACES_DISABLED")));
        assertEquals(Kind.MISCONFIGURED, PlacesErrors.kind(e(503, "PLACES_MISCONFIGURED")));
        assertEquals(Kind.UPSTREAM, PlacesErrors.kind(e(502, "PLACES_UPSTREAM_ERROR")));
        assertEquals(Kind.RATE_LIMITED, PlacesErrors.kind(e(429, "RATE_LIMITED")));
        assertEquals(Kind.NETWORK, PlacesErrors.kind(ApiException.network(new java.io.IOException("offline"))));
        assertEquals(Kind.LOCATION_UNAVAILABLE, PlacesErrors.kind(e(0, PlacesErrors.LOCATION_UNAVAILABLE)));
        assertEquals(Kind.UPSTREAM, PlacesErrors.kind(e(502, "INTERNAL")));
        assertEquals(Kind.OTHER, PlacesErrors.kind(e(500, "INTERNAL")));
    }

    @Test
    public void serverSideProblemsAreNotRetryableAndFallBackToMapsApp() {
        assertTrue(PlacesErrors.serverUnavailable(Kind.DISABLED));
        assertTrue(PlacesErrors.serverUnavailable(Kind.MISCONFIGURED));
        assertFalse(PlacesErrors.retryable(Kind.DISABLED));
        assertFalse(PlacesErrors.retryable(Kind.MISCONFIGURED));
        for (Kind k : new Kind[]{Kind.UPSTREAM, Kind.NETWORK, Kind.RATE_LIMITED, Kind.LOCATION_UNAVAILABLE}) {
            assertTrue(k.name(), PlacesErrors.retryable(k));
            assertFalse(k.name(), PlacesErrors.serverUnavailable(k));
        }
    }

    @Test
    public void mapsAppSearchNeverIncludesOurData() {
        assertEquals("geo:0,0?q=rizal%20park", PlaceLinks.searchUri(" rizal park "));
        assertEquals("geo:0,0?q=parks%20near%20me", PlaceLinks.searchUri(""));
        assertEquals("geo:0,0?q=parks%20near%20me", PlaceLinks.searchUri(null));
    }
}
