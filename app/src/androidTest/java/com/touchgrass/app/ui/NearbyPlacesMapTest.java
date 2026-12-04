package com.touchgrass.app.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isSelected;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.CoreMatchers.allOf;
import static org.hamcrest.CoreMatchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.touchgrass.app.AppContainer;
import com.touchgrass.app.FakeMapRenderer;
import com.touchgrass.app.FakeRepositories;
import com.touchgrass.app.R;
import com.touchgrass.app.TouchGrassApp;
import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.location.PermissionFlow;
import com.touchgrass.app.map.MapConfig;
import com.touchgrass.app.map.MapRenderers;
import com.touchgrass.app.model.MapArea;
import com.touchgrass.app.model.Place;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;

/**
 * Nearby Places with the free OpenStreetMap provider and a map, against fakes: no network, no
 * real map tiles, no real location, and no public Overpass requests.
 * Run with: ./gradlew connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4.class)
public class NearbyPlacesMapTest {

    private FakeRepositories.Places places;
    private FakeRepositories.Location location;
    private FakeMapRenderer map;
    private MapRenderers.Kind askedFor;

    @Before
    public void setUp() {
        places = new FakeRepositories.Places().osm();
        places.items = Arrays.asList(
                new Place("p1", "Sample Park (test)", "1 Example Rd", 14.58, 120.98, null),
                new Place("p2", "Second Garden (test)", null, 14.59, 120.99, null));
        location = new FakeRepositories.Location();
        map = new FakeMapRenderer();
        MapRenderers.setFactoryForTests(kind -> {
            askedFor = kind;
            return map;
        });
        TouchGrassApp.setContainerForTests(new AppContainer(new FakeRepositories.Auth(), new FakeRepositories.Quests(),
                new FakeRepositories.Profile(), new FakeRepositories.Progress(), new FakeRepositories.Challenges(),
                places, location));
        Tasks.setExecutorsForTests(Runnable::run, Runnable::run);
    }

    @After
    public void tearDown() {
        TouchGrassApp.setContainerForTests(null);
        MapRenderers.setFactoryForTests(null);
    }

    @Test
    public void osm_showsTheFreeMapWithPersistentCredits() {
        ActivityScenario.launch(NearbyPlacesActivity.class);
        assertEquals(MapRenderers.Kind.MAPLIBRE, askedFor);
        onView(withId(R.id.map_section)).check(matches(isDisplayed()));
        onView(withId(R.id.tv_map_attribution)).check(matches(withText(MapConfig.OPENFREEMAP_ATTRIBUTION)));
        onView(withId(R.id.btn_search_area)).check(matches(isDisplayed()));
        onView(withId(R.id.state_message)).check(matches(withText(R.string.places_intro_area)));
        // The map was attached after the status call and caught up with the Activity lifecycle.
        assertTrue(map.started);
        assertTrue(map.resumed);
    }

    @Test
    public void osm_searchThisAreaSearchesTheVisibleMap() {
        ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.btn_search_area)).perform(click());
        assertEquals(1, places.areaCalls);
        assertEquals(map.area, places.lastArea);
        assertNull(places.lastAreaQuery);
        assertEquals(0, places.nearbyCalls);
        assertEquals(2, map.shown.size());
        assertEquals(0, map.fitCalls); // the user picked this view; don't move it
        onView(withText("Sample Park (test)")).check(matches(isDisplayed()));
        onView(withId(R.id.tv_attribution)).check(matches(withText("© OpenStreetMap contributors")));
        onView(withId(R.id.btn_search_area)).check(matches(withEffectiveVisibility(Visibility.GONE)));
    }

    @Test
    public void osm_searchThisAreaReappearsOnlyAfterTheMapMoves() {
        ActivityScenario<NearbyPlacesActivity> s = ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.btn_search_area)).perform(click());
        s.onActivity(a -> map.listener.onCameraIdle()); // camera settled where we searched
        onView(withId(R.id.btn_search_area)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        map.area = new MapArea(14.60, 120.97, 14.65, 121.02); // user panned north
        s.onActivity(a -> map.listener.onCameraIdle());
        onView(withId(R.id.btn_search_area)).check(matches(isDisplayed()));
    }

    @Test
    public void osm_permissionDeniedStillSearchesTheVisibleArea() {
        ActivityScenario<NearbyPlacesActivity> s = ActivityScenario.launch(NearbyPlacesActivity.class);
        s.onActivity(a -> a.onPermissionOutcome(PermissionFlow.Outcome.PERMANENTLY_DENIED));
        onView(withId(R.id.tv_permission_message)).check(matches(withText(R.string.places_permission_blocked)));
        onView(withId(R.id.btn_search_area)).perform(click());
        assertEquals(1, places.areaCalls);
        assertEquals(0, places.nearbyCalls);
        onView(withText("Second Garden (test)")).check(matches(isDisplayed()));
    }

    @Test
    public void osm_nameSearchLooksOnlyWithinTheMapArea() {
        ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.et_place_search)).perform(replaceText("garden"), closeSoftKeyboard());
        onView(withId(R.id.btn_place_search)).perform(click());
        assertEquals(1, places.areaCalls);
        assertEquals("garden", places.lastAreaQuery);
        assertEquals(0, places.searchCalls); // no worldwide name search
    }

    @Test
    public void osm_tooLargeAreaAsksToZoomInWithoutCallingTheServer() {
        map.area = new MapArea(14.0, 120.0, 15.5, 121.5);
        ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.btn_search_area)).perform(click());
        assertEquals(0, places.areaCalls);
    }

    @Test
    public void osm_markerTapHighlightsTheListItem() {
        ActivityScenario<NearbyPlacesActivity> s = ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.btn_search_area)).perform(click());
        s.onActivity(a -> map.listener.onMarkerSelected("p2"));
        assertEquals("p2", map.selected);
        onView(allOf(withId(R.id.place_card), hasDescendant(withText("Second Garden (test)"))))
                .check(matches(isSelected()));
        onView(allOf(withId(R.id.place_card), hasDescendant(withText("Sample Park (test)"))))
                .check(matches(not(isSelected())));
    }

    @Test
    public void osm_listTapSelectsAndCentresTheMarker() {
        ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.btn_search_area)).perform(click());
        onView(withText("Sample Park (test)")).perform(click());
        assertEquals("p1", map.selected);
        onView(allOf(withId(R.id.place_card), hasDescendant(withText("Sample Park (test)"))))
                .check(matches(isSelected()));
    }

    @Test
    public void osm_busyServiceSaysSoAndOnlyRetriesWhenAsked() {
        places.failure = FakeRepositories.error(503, "PLACES_BUSY", "busy");
        ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.btn_search_area)).perform(click());
        onView(withId(R.id.state_message)).check(matches(withText(R.string.places_busy)));
        assertEquals(1, places.areaCalls); // no automatic retry
        places.failure = null;
        onView(withId(R.id.state_action)).perform(click());
        assertEquals(2, places.areaCalls);
        onView(withText("Sample Park (test)")).check(matches(isDisplayed()));
    }

    @Test
    public void osm_timeoutHasItsOwnMessage() {
        places.failure = FakeRepositories.error(504, "PLACES_TIMEOUT", "slow");
        ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.btn_search_area)).perform(click());
        onView(withId(R.id.state_message)).check(matches(withText(R.string.places_timeout)));
    }

    @Test
    public void osm_useMyLocationSearchesNearbyAndFitsTheMap() {
        location.permission = true;
        ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.btn_use_location)).perform(click());
        assertEquals(1, places.nearbyCalls);
        assertEquals(1, map.fitCalls);
        onView(withText("Sample Park (test)")).check(matches(isDisplayed()));
    }

    @Test
    public void osm_mapIsReleasedWithTheScreen() {
        ActivityScenario<NearbyPlacesActivity> s = ActivityScenario.launch(NearbyPlacesActivity.class);
        s.close();
        assertTrue(map.destroyed);
        assertFalse(map.resumed);
        assertNull(map.listener);
    }
}
