package com.touchgrass.app;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasErrorText;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.content.Context;
import android.content.Intent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.ui.AuthActivity;
import com.touchgrass.app.ui.MainActivity;
import com.touchgrass.app.ui.QuestDetailActivity;
import com.touchgrass.app.ui.WelcomeActivity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * UI behaviour against fake repositories (no network). Background work runs synchronously
 * so Espresso sees the final state. Run with: ./gradlew connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4.class)
public class UiStateTest {

    private FakeRepositories.Auth auth;
    private FakeRepositories.Quests quests;
    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        auth = new FakeRepositories.Auth();
        quests = new FakeRepositories.Quests();
        TouchGrassApp.setContainerForTests(FakeRepositories.container(auth, quests));
        Tasks.setExecutorsForTests(Runnable::run, Runnable::run);
    }

    @After
    public void tearDown() {
        TouchGrassApp.setContainerForTests(null);
    }

    private ActivityScenario<AuthActivity> launchAuth(String mode) {
        Intent i = new Intent(context, AuthActivity.class).putExtra(AuthActivity.EXTRA_MODE, mode);
        return ActivityScenario.launch(i);
    }

    @Test
    public void login_showsServerCredentialErrorInline() {
        auth.failure = FakeRepositories.error(401, "INVALID_CREDENTIALS", "Email or password is incorrect.");
        launchAuth(AuthActivity.MODE_LOG_IN);
        onView(withId(R.id.et_email)).perform(replaceText("alex@example.com"));
        onView(withId(R.id.et_password)).perform(replaceText("wrong-password"), closeSoftKeyboard());
        onView(withId(R.id.btn_submit)).perform(click());
        onView(withId(R.id.et_password)).check(matches(hasErrorText("Email or password is incorrect.")));
        assertEquals(1, auth.calls);
    }

    @Test
    public void signUp_validatesOnDeviceBeforeCallingTheServer() {
        launchAuth(AuthActivity.MODE_SIGN_UP);
        onView(withId(R.id.et_email)).perform(replaceText("sam@example.com"), closeSoftKeyboard());
        onView(withId(R.id.et_password)).perform(replaceText("longenough1"), closeSoftKeyboard());
        onView(withId(R.id.et_confirm)).perform(replaceText("different1"), closeSoftKeyboard());
        onView(withId(R.id.btn_submit)).perform(click());
        onView(withId(R.id.et_first_name)).check(matches(hasErrorText(context.getString(R.string.error_required))));
        onView(withId(R.id.et_confirm)).check(matches(hasErrorText(context.getString(R.string.error_confirm))));
        assertEquals("no request until the form is valid", 0, auth.calls);
    }

    @Test
    public void networkFailure_showsFormError() {
        auth.failure = FakeRepositories.error(0, "NETWORK_ERROR", "Network unavailable");
        launchAuth(AuthActivity.MODE_LOG_IN);
        onView(withId(R.id.et_email)).perform(replaceText("alex@example.com"));
        onView(withId(R.id.et_password)).perform(replaceText("whatever"), closeSoftKeyboard());
        onView(withId(R.id.btn_submit)).perform(click());
        onView(withId(R.id.tv_form_error)).check(matches(withText(R.string.error_network)));
    }

    @Test
    public void savedSession_skipsWelcomeAndShowsHome() {
        auth.session = true;
        ActivityScenario.launch(WelcomeActivity.class);
        onView(withText("Hey, Alex!")).check(matches(isDisplayed()));
    }

    @Test
    public void explore_showsEmptyState() {
        auth.session = true;
        quests.catalog.clear();
        ActivityScenario.launch(new Intent(context, MainActivity.class).putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_EXPLORE));
        onView(withId(R.id.state_message)).check(matches(withText(R.string.explore_empty)));
    }

    @Test
    public void explore_errorThenRetry() {
        auth.session = true;
        quests.searchFailure = FakeRepositories.error(0, "NETWORK_ERROR", "Network unavailable");
        ActivityScenario.launch(new Intent(context, MainActivity.class).putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_EXPLORE));
        onView(withId(R.id.state_message)).check(matches(withText(R.string.error_network)));

        quests.searchFailure = null;
        onView(withId(R.id.state_action)).perform(click());
        onView(withText("Golden Hour Walk")).check(matches(isDisplayed()));
    }

    @Test
    public void questDetail_acceptTurnsIntoCheckIn() {
        auth.session = true;
        ActivityScenario.launch(new Intent(context, QuestDetailActivity.class).putExtra(QuestDetailActivity.EXTRA_QUEST_ID, "q1"));
        onView(withId(R.id.tv_action)).check(matches(withText(R.string.accept_quest)));
        onView(withId(R.id.btn_action)).perform(click());
        onView(withId(R.id.tv_action)).check(matches(withText(R.string.check_in)));
        assertEquals(1, quests.acceptCalls);

        onView(withId(R.id.btn_action)).perform(click());
        assertEquals(1, quests.checkInCalls);
        onView(withText(R.string.check_in_title)).check(matches(isDisplayed()));
    }

    @Test
    public void questDetail_checkInShowsCompletionWithTheXpTheServerAwarded() {
        auth.session = true;
        quests.activeAssignmentId = "uq1";
        ActivityScenario.launch(new Intent(context, QuestDetailActivity.class).putExtra(QuestDetailActivity.EXTRA_QUEST_ID, "q1"));
        onView(withId(R.id.tv_action)).check(matches(withText(R.string.check_in)));
        onView(withId(R.id.btn_action)).perform(click());
        assertEquals(1, quests.checkInCalls);
        onView(withText(R.string.check_in_title)).check(matches(isDisplayed()));
        onView(withText(containsString("+250 XP"))).check(matches(isDisplayed()));
        onView(withText(containsString("First Step"))).check(matches(isDisplayed()));
        // Behind the dialog the quest reads as completed and can't be checked in again.
        onView(withId(R.id.tv_action)).check(matches(withText(R.string.quest_completed_button)));
        onView(withId(R.id.btn_action)).check(matches(not(isEnabled())));
        assertNull(quests.activeAssignmentId);
    }

    @Test
    public void questDetail_failedCheckInKeepsTheQuestActiveAndRetryable() {
        auth.session = true;
        quests.activeAssignmentId = "uq1";
        quests.checkInFailure = FakeRepositories.error(415, "UNSUPPORTED_MEDIA_TYPE",
                "Send a JSON body with Content-Type: application/json ({} when there is no input).");
        ActivityScenario.launch(new Intent(context, QuestDetailActivity.class).putExtra(QuestDetailActivity.EXTRA_QUEST_ID, "q1"));
        onView(withId(R.id.btn_action)).perform(click());
        assertEquals(1, quests.checkInCalls);
        // Not marked complete: no celebration, the button still offers Check In, the quest is still active.
        onView(withText(R.string.check_in_title)).check(doesNotExist());
        onView(withId(R.id.tv_action)).check(matches(withText(R.string.check_in)));
        onView(withId(R.id.btn_action)).check(matches(isEnabled()));
        assertEquals("uq1", quests.activeAssignmentId);

        quests.checkInFailure = null;
        onView(withId(R.id.btn_action)).perform(click());
        assertEquals(2, quests.checkInCalls);
        onView(withText(R.string.check_in_title)).check(matches(isDisplayed()));
    }
}
