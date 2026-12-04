package com.touchgrass.app.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.touchgrass.app.AppContainer;
import com.touchgrass.app.R;
import com.touchgrass.app.TouchGrassApp;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.async.TaskScope;
import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.model.Challenge;
import com.touchgrass.app.util.ErrorMessages;
import com.touchgrass.app.util.Icons;
import com.touchgrass.app.util.ProgressText;

import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** One challenge: details, live joined count, your progress, join / leave. */
public class ChallengeDetailActivity extends AppCompatActivity {

    static final String EXTRA_ID = "challengeId";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, MMM d, h:mm a", Locale.US);

    private final TaskScope tasks = new TaskScope();
    private StateView state;
    private String challengeId;
    private Challenge challenge;
    private boolean loadedOnce;
    /** True while join/leave is in flight: ignores duplicate taps. */
    private boolean busy;

    public static Intent intent(Context context, String challengeId) {
        return new Intent(context, ChallengeDetailActivity.class).putExtra(EXTRA_ID, challengeId);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_challenge_detail);
        challengeId = getIntent().getStringExtra(EXTRA_ID);
        if (challengeId == null) {
            finish();
            return;
        }
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_detail_join).setOnClickListener(v -> join());
        findViewById(R.id.btn_detail_leave).setOnClickListener(v -> confirmLeave());
        state = new StateView(findViewById(R.id.state_root), findViewById(R.id.detail_content));
        load();
    }

    @Override
    protected void onDestroy() {
        tasks.cancelAll();
        super.onDestroy();
    }

    private void load() {
        if (!loadedOnce) state.showLoading();
        AppContainer c = TouchGrassApp.container(this);
        tasks.add(Tasks.run(() -> c.challenges.detail(challengeId), new Tasks.Callback<Challenge>() {
            @Override public void onSuccess(Challenge value) {
                loadedOnce = true;
                bind(value);
                state.showContent();
            }

            @Override public void onError(ApiException error) {
                if (error.isUnauthorized()) return;
                if (error.getStatus() == 404) {
                    state.showEmpty(getString(R.string.challenge_not_found));
                } else {
                    state.showError(ErrorMessages.of(ChallengeDetailActivity.this, error), ChallengeDetailActivity.this::load);
                }
            }
        }));
    }

    private void bind(Challenge c) {
        challenge = c;
        Clock clock = Clock.systemDefaultZone();
        ((ImageView) findViewById(R.id.iv_cover)).setImageResource(Icons.challengeCover(c.getImageKey()));
        ((TextView) findViewById(R.id.tv_detail_title)).setText(c.getTitle());
        ((TextView) findViewById(R.id.tv_detail_status)).setText(ProgressText.challengeTiming(c, clock.instant(), clock.getZone()));
        ((TextView) findViewById(R.id.tv_detail_description)).setText(c.getDescription());
        ((TextView) findViewById(R.id.tv_detail_goal)).setText(c.getGoalLabel());
        ((TextView) findViewById(R.id.tv_detail_dates)).setText(getString(R.string.challenge_dates,
                c.getStartsAt().atZone(clock.getZone()).format(DATE), c.getEndsAt().atZone(clock.getZone()).format(DATE),
                ProgressText.challengeLength(c.getDurationDays())));
        ((TextView) findViewById(R.id.tv_detail_participants)).setText(ProgressText.participants(c.getParticipantsCount()));

        View progressCard = findViewById(R.id.card_detail_progress);
        Challenge.Progress p = c.getProgress();
        if (c.isJoined() && p != null) {
            progressCard.setVisibility(View.VISIBLE);
            String text = ProgressText.challengeProgress(c.getMetric(), p.current, p.target);
            ((TextView) findViewById(R.id.tv_detail_progress)).setText(text);
            ProgressBar bar = findViewById(R.id.pb_detail);
            bar.setProgress(Math.min(100, p.percent));
            bar.setContentDescription(getString(R.string.cd_challenge_progress, text));
            ((TextView) findViewById(R.id.tv_detail_progress_note)).setText(p.completed
                    ? getString(R.string.challenge_done_note)
                    : Challenge.METRIC_OUTDOOR_MINUTES.equals(c.getMetric())
                    ? getString(R.string.challenge_minutes_note) : getString(R.string.challenge_since_join_note));
        } else {
            progressCard.setVisibility(View.GONE);
        }

        View join = findViewById(R.id.btn_detail_join);
        View leave = findViewById(R.id.btn_detail_leave);
        TextView joinLabel = findViewById(R.id.tv_detail_join);
        if (c.isEnded()) {
            join.setVisibility(c.isJoined() ? View.GONE : View.VISIBLE);
            joinLabel.setText(R.string.challenge_ended);
            join.setEnabled(false);
            join.setAlpha(0.6f);
            leave.setVisibility(View.GONE);
        } else if (c.isJoined()) {
            join.setVisibility(View.GONE);
            leave.setVisibility(View.VISIBLE);
        } else {
            join.setVisibility(View.VISIBLE);
            joinLabel.setText(R.string.challenge_join);
            leave.setVisibility(View.GONE);
        }
        setBusy(false);
    }

    private void setBusy(boolean value) {
        busy = value;
        View join = findViewById(R.id.btn_detail_join);
        View leave = findViewById(R.id.btn_detail_leave);
        boolean ended = challenge != null && challenge.isEnded();
        join.setEnabled(!value && !ended);
        join.setAlpha(join.isEnabled() ? 1f : 0.6f);
        leave.setEnabled(!value);
        leave.setAlpha(value ? 0.6f : 1f);
        if (value) ((TextView) findViewById(R.id.tv_detail_join)).setText(R.string.challenge_joining);
    }

    private void join() {
        if (busy || challenge == null) return;
        setBusy(true);
        AppContainer c = TouchGrassApp.container(this);
        tasks.add(Tasks.run(() -> c.challenges.join(challengeId), new Tasks.Callback<Challenge>() {
            @Override public void onSuccess(Challenge value) {
                bind(value);
                Toast.makeText(ChallengeDetailActivity.this, getString(R.string.challenge_joined_toast, value.getTitle()),
                        Toast.LENGTH_SHORT).show();
            }

            @Override public void onError(ApiException error) {
                if (error.isUnauthorized()) return;
                bind(challenge);
                Toast.makeText(ChallengeDetailActivity.this, ErrorMessages.of(ChallengeDetailActivity.this, error),
                        Toast.LENGTH_LONG).show();
                if ("CHALLENGE_ENDED".equals(error.getCode()) || "CHALLENGE_UNAVAILABLE".equals(error.getCode())) load();
            }
        }));
    }

    private void confirmLeave() {
        if (busy || challenge == null) return;
        new AlertDialog.Builder(this)
                .setTitle(R.string.challenge_leave_title)
                .setMessage(R.string.challenge_leave_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.challenge_leave, (d, w) -> leave())
                .show();
    }

    private void leave() {
        if (busy) return;
        setBusy(true);
        AppContainer c = TouchGrassApp.container(this);
        tasks.add(Tasks.run(() -> {
            c.challenges.leave(challengeId);
            return c.challenges.detail(challengeId);
        }, new Tasks.Callback<Challenge>() {
            @Override public void onSuccess(Challenge value) {
                bind(value);
                Toast.makeText(ChallengeDetailActivity.this, R.string.challenge_left_toast, Toast.LENGTH_SHORT).show();
            }

            @Override public void onError(ApiException error) {
                if (error.isUnauthorized()) return;
                bind(challenge);
                Toast.makeText(ChallengeDetailActivity.this, ErrorMessages.of(ChallengeDetailActivity.this, error),
                        Toast.LENGTH_LONG).show();
            }
        }));
    }
}
