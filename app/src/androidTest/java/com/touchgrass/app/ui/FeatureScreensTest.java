package com.touchgrass.app.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertEquals;

import android.content.Context;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.touchgrass.app.AppContainer;
import com.touchgrass.app.FakeRepositories;
import com.touchgrass.app.R;
import com.touchgrass.app.TouchGrassApp;
import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.location.PermissionFlow;
import com.touchgrass.app.map.MapRenderers;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Progress, Challenges and Nearby Places against fakes (no network, no real location).
 * Run with: ./gradlew connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4.class)
public class FeatureScreensTest {

    private Context context;
    private FakeRepositories.Progress progress;
    private FakeRepositories.Challenges challenges;
    private FakeRepositories.Places places;
    private FakeRepositories.Location location;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        progress = new FakeRepositories.Progress();
        challenges = new FakeRepositories.Challenges();
        places = new FakeRepositories.Places();
        location = new FakeRepositories.Location();
        TouchGrassApp.setContainerForTests(new AppContainer(new FakeRepositories.Auth(), new FakeRepositories.Quests(),
                new FakeRepositories.Profile(), progress, challenges, places, location));
        Tasks.setExecutorsForTests(Runnable::run, Runnable::run);
        // These cases cover the list-only screen (e.g. Google results without a Google map key);
        // the map cases are in NearbyPlacesMapTest.
        MapRenderers.setFactoryForTests(kind -> null);
    }

    @After
    public void tearDown() {
        TouchGrassApp.setContainerForTests(null);
        MapRenderers.setFactoryForTests(null);
    }

    // ----- Progress -----

    @Test
    public void progress_newWeekShowsZeroAndTextSummary() {
        ActivityScenario.launch(ProgressActivity.class);
        onView(withId(R.id.tv_ring_total)).check(matches(withText("0m")));
        onView(withId(R.id.tv_goal)).check(matches(withText("0m of 2h goal")));
        onView(withId(R.id.tv_chart_summary)).perform(scrollTo()).check(matches(isDisplayed()));
    }

    @Test
    public void progress_errorShowsRetry() {
        progress.weekFailure = FakeRepositories.error(0, "NETWORK_ERROR", "offline");
        ActivityScenario.launch(ProgressActivity.class);
        onView(withId(R.id.state_message)).check(matches(withText(context.getString(R.string.error_network))));
        progress.weekFailure = null;
        onView(withId(R.id.state_action)).perform(click());
        onView(withId(R.id.tv_ring_total)).check(matches(withText("0m")));
    }

    @Test
    public void progress_startThenStopLogsSelfReportedTime() {
        ActivityScenario.launch(ProgressActivity.class);
        onView(withId(R.id.btn_session)).perform(scrollTo(), click());
        assertEquals(1, progress.startCalls);
        onView(withId(R.id.tv_session_button)).check(matches(withText(R.string.session_stop)));
        onView(withId(R.id.btn_session)).perform(scrollTo(), click());
        assertEquals(1, progress.finishCalls);
        onView(withId(R.id.tv_session_button)).check(matches(withText(R.string.session_start)));
        onView(withId(R.id.tv_ring_total)).perform(scrollTo()).check(matches(withText("30m")));
    }

    // ----- Challenges -----

    @Test
    public void challenges_joinFromDetailThenLeave() {
        ActivityScenario.launch(ChallengeDetailActivity.intent(context, "c1"));
        onView(withId(R.id.tv_detail_participants)).check(matches(withText("0 joined")));
        onView(withId(R.id.btn_detail_join)).perform(scrollTo(), click());
        assertEquals(1, challenges.joinCalls);
        onView(withId(R.id.tv_detail_participants)).check(matches(withText("1 joined")));
        onView(withId(R.id.tv_detail_progress)).perform(scrollTo()).check(matches(withText("0 / 5")));
        onView(withId(R.id.btn_detail_leave)).perform(scrollTo(), click());
        onView(withText(R.string.challenge_leave)).perform(click()); // confirm dialog
        assertEquals(1, challenges.leaveCalls);
        onView(withId(R.id.btn_detail_join)).perform(scrollTo()).check(matches(isDisplayed()));
    }

    @Test
    public void challenges_joinedTabEmptyStateOffersBrowse() {
        ActivityScenario.launch(ChallengesActivity.class);
        onView(withId(R.id.tab_joined)).perform(click());
        onView(withId(R.id.state_message)).check(matches(withText(R.string.challenges_empty_joined)));
        onView(withId(R.id.state_action)).check(matches(withText(R.string.challenges_browse)));
    }

    // ----- Nearby places -----

    @Test
    public void places_permissionDeniedKeepsManualSearch() {
        ActivityScenario<NearbyPlacesActivity> s = ActivityScenario.launch(NearbyPlacesActivity.class);
        s.onActivity(a -> a.onPermissionOutcome(PermissionFlow.Outcome.PERMANENTLY_DENIED));
        onView(withId(R.id.tv_permission_message)).check(matches(withText(R.string.places_permission_blocked)));
        onView(withId(R.id.btn_permission_action)).check(matches(withText(R.string.places_open_settings)));
        assertEquals(0, places.nearbyCalls);

        onView(withId(R.id.et_place_search)).perform(replaceText("rizal park"), closeSoftKeyboard());
        onView(withId(R.id.btn_place_search)).perform(click());
        assertEquals(1, places.searchCalls);
        onView(withText("Sample Park (test)")).check(matches(isDisplayed()));
        onView(withId(R.id.tv_attribution)).check(matches(withText("Google Maps")));
    }

    @Test
    public void places_withPermissionUsesOneFix() {
        location.permission = true;
        ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.btn_use_location)).perform(click());
        assertEquals(1, places.nearbyCalls);
        onView(withText("Sample Park (test)")).check(matches(isDisplayed()));
    }

    @Test
    public void places_disabledServerSaysSoUpFrontAndNeverAsksForLocation() {
        places.enabled = false;
        ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.state_message)).check(matches(withText(R.string.places_disabled)));
        onView(withId(R.id.state_action)).check(matches(withText(R.string.places_search_in_maps)));
        onView(withId(R.id.btn_use_location)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        assertEquals(0, places.searchCalls);
        assertEquals(0, places.nearbyCalls);
    }

    @Test
    public void places_placeholderServerKeySaysSetupNeedsAttentionUpFront() {
        places.misconfigured = true;
        ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.state_message)).check(matches(withText(R.string.places_misconfigured)));
        onView(withId(R.id.btn_use_location)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        assertEquals(0, places.searchCalls);
        assertEquals(0, places.nearbyCalls);
    }

    @Test
    public void places_rejectedServerKeyIsNotBlamedOnTheUser() {
        places.failure = FakeRepositories.error(503, "PLACES_MISCONFIGURED", "setup needs attention");
        ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.et_place_search)).perform(replaceText("park"), closeSoftKeyboard());
        onView(withId(R.id.btn_place_search)).perform(click());
        onView(withId(R.id.state_message)).check(matches(withText(R.string.places_misconfigured)));
        onView(withId(R.id.btn_use_location)).check(matches(withEffectiveVisibility(Visibility.GONE)));
    }

    @Test
    public void places_upstreamFailureOffersRetry() {
        places.failure = FakeRepositories.error(502, "PLACES_UPSTREAM_ERROR", "no response");
        ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.et_place_search)).perform(replaceText("park"), closeSoftKeyboard());
        onView(withId(R.id.btn_place_search)).perform(click());
        onView(withId(R.id.state_message)).check(matches(withText(R.string.places_upstream)));
        places.failure = null;
        onView(withId(R.id.state_action)).perform(click());
        onView(withText("Sample Park (test)")).check(matches(isDisplayed()));
        assertEquals(2, places.searchCalls);
    }

    @Test
    public void places_rateLimitHasItsOwnMessage() {
        places.failure = FakeRepositories.error(429, "RATE_LIMITED", "slow down");
        ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.et_place_search)).perform(replaceText("park"), closeSoftKeyboard());
        onView(withId(R.id.btn_place_search)).perform(click());
        onView(withId(R.id.state_message)).check(matches(withText(R.string.places_rate_limited)));
    }

    @Test
    public void places_noResultsSaysSo() {
        places.empty = true;
        ActivityScenario.launch(NearbyPlacesActivity.class);
        onView(withId(R.id.et_place_search)).perform(replaceText("zzz"), closeSoftKeyboard());
        onView(withId(R.id.btn_place_search)).perform(click());
        onView(withId(R.id.state_message)).check(matches(withText(R.string.places_empty)));
    }
}
