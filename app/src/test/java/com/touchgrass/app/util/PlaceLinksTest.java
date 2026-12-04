package com.touchgrass.app.util;

import static org.junit.Assert.assertEquals;

import com.touchgrass.app.model.Place;

import org.junit.Test;

public class PlaceLinksTest {

    @Test
    public void googleResultsOpenGooglesOwnHttpsLink() {
        Place p = new Place("g1", "Rizal Park", null, 14.58, 120.97, "https://maps.google.com/?cid=1");
        assertEquals("https://maps.google.com/?cid=1", PlaceLinks.uriFor(p));
    }

    @Test
    public void openStreetMapResultsOpenInTheUsersMapsAppByCoordinates() {
        Place p = new Place("osm:way/1001", "Paco Park", null, 14.5807, 120.9886,
                "https://www.openstreetmap.org/way/1001");
        assertEquals("geo:14.580700,120.988600?q=14.580700,120.988600(Paco%20Park)", PlaceLinks.uriFor(p));
    }

    @Test
    public void untrustedOrMissingLinksFallBackToGeo() {
        Place p = new Place("x", "A&B Garden", null, 1.5, 2.25, "http://example.invalid/x");
        assertEquals("geo:1.500000,2.250000?q=1.500000,2.250000(A%26B%20Garden)", PlaceLinks.uriFor(p));
    }
}
