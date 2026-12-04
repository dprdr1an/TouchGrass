package com.touchgrass.app.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.touchgrass.app.AppContainer;
import com.touchgrass.app.R;
import com.touchgrass.app.TouchGrassApp;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.async.TaskScope;
import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.model.Achievement;
import com.touchgrass.app.model.ActivityItem;
import com.touchgrass.app.model.DayBucket;
import com.touchgrass.app.model.OutdoorSession;
import com.touchgrass.app.model.WeeklyProgress;
import com.touchgrass.app.util.ErrorMessages;
import com.touchgrass.app.util.Icons;
import com.touchgrass.app.util.ProgressText;
import com.touchgrass.app.util.TimeFormat;
import com.touchgrass.app.view.ProgressRingView;
import com.touchgrass.app.view.WeeklyBarChartView;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Personal progress for the current week. Outdoor time comes only from the self-reported session
 * timer on this screen (never inferred from quests or XP); everything shown is computed by the
 * server from the user's own records.
 */
public class ProgressActivity extends AppCompatActivity {

    private static final DateTimeFormatter RANGE = DateTimeFormatter.ofPattern("MMM d", Locale.US);

    private final TaskScope tasks = new TaskScope();
    private final Handler ticker = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::updateTimer;
    private StateView state;
    private boolean loadedOnce;
    /** True while a start/stop request is in flight: blocks duplicate taps. */
    private boolean sessionBusy;
    private OutdoorSession activeSession;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_progress);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.tv_view_all).setOnClickListener(v ->
                startActivity(new Intent(this, AchievementsActivity.class)));
        findViewById(R.id.btn_session).setOnClickListener(v -> toggleSession());
        state = new StateView(findViewById(R.id.state_root), findViewById(R.id.progress_content));
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    @Override
    protected void onPause() {
        ticker.removeCallbacks(tick);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        tasks.cancelAll();
        ticker.removeCallbacks(tick);
        super.onDestroy();
    }

    private void load() {
        if (!loadedOnce) state.showLoading();
        AppContainer c = TouchGrassApp.container(this);
        tasks.add(Tasks.run(c.progress::week, new Tasks.Callback<WeeklyProgress>() {
            @Override public void onSuccess(WeeklyProgress progress) {
                loadedOnce = true;
                bind(progress);
                state.showContent();
            }

            @Override public void onError(ApiException error) {
                if (error.isUnauthorized()) return;
                if (loadedOnce) {
                    Toast.makeText(ProgressActivity.this, ErrorMessages.of(ProgressActivity.this, error), Toast.LENGTH_LONG).show();
                } else {
                    state.showError(ErrorMessages.of(ProgressActivity.this, error), ProgressActivity.this::load);
                }
            }
        }));
    }

    private void bind(WeeklyProgress p) {
        ((TextView) findViewById(R.id.tv_week_range)).setText(getString(R.string.progress_week_range,
                p.getStart().format(RANGE), p.getEnd().format(RANGE)));

        // Goal ring: numbers are real text; the ring itself gets a spoken summary.
        String goalText = ProgressText.goal(p.getTotalMinutes(), p.getGoalMinutes());
        ProgressRingView ring = findViewById(R.id.ring_goal);
        ring.setPercent(p.getGoalPercent());
        ring.setContentDescription(getString(R.string.cd_goal_ring, goalText, p.getGoalPercent()));
        ((TextView) findViewById(R.id.tv_ring_total)).setText(ProgressText.duration(p.getTotalMinutes()));
        ((TextView) findViewById(R.id.tv_ring_percent)).setText(getString(R.string.percent_value, p.getGoalPercent()));
        ((TextView) findViewById(R.id.tv_goal)).setText(goalText);
        ((TextView) findViewById(R.id.tv_goal_remaining)).setText(
                ProgressText.remaining(p.getTotalMinutes(), p.getGoalMinutes()));
        ((TextView) findViewById(R.id.tv_sessions)).setText(getResources().getQuantityString(
                R.plurals.progress_sessions, p.getSessionsCount(), p.getSessionsCount()));

        // Chart + the same data as text.
        List<DayBucket> days = p.getDays();
        int[] minutes = new int[days.size()];
        String[] labels = new String[days.size()];
        int today = -1;
        LocalDate now = LocalDate.now(Clock.systemDefaultZone());
        for (int i = 0; i < days.size(); i++) {
            minutes[i] = days.get(i).getOutdoorMinutes();
            labels[i] = ProgressText.dayInitial(days.get(i));
            if (p.isCurrentWeek() && days.get(i).getDate().equals(now)) today = i;
        }
        String summary = ProgressText.chartSummary(days);
        WeeklyBarChartView chart = findViewById(R.id.chart_week);
        chart.setData(minutes, labels, today);
        chart.setContentDescription(summary);
        ((TextView) findViewById(R.id.tv_chart_summary)).setText(summary);

        bindAchievements(p.getAchievements());
        bindActivity(p.getRecentActivity());
        bindSession(p.getActiveSession());
    }

    private void bindAchievements(List<Achievement> list) {
        LinearLayout container = findViewById(R.id.ll_achievements);
        container.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (Achievement a : list) {
            View row = inflater.inflate(R.layout.item_achievement_progress, container, false);
            boolean unlocked = a.isUnlocked();
            row.findViewById(R.id.fl_badge).setBackgroundResource(
                    unlocked ? R.drawable.bg_achievement : R.drawable.bg_achievement_locked);
            ImageView icon = row.findViewById(R.id.iv_badge);
            icon.setImageResource(unlocked ? Icons.achievement(a.getIconKey()) : R.drawable.ic_lock);
            icon.setImageTintList(ColorStateList.valueOf(getColor(unlocked ? R.color.green : R.color.text_muted)));
            ((TextView) row.findViewById(R.id.tv_badge_name)).setText(a.getName());
            ((TextView) row.findViewById(R.id.tv_badge_desc)).setText(a.getDescription());
            TextView count = row.findViewById(R.id.tv_badge_count);
            ProgressBar bar = row.findViewById(R.id.pb_badge);
            String state;
            if (unlocked) {
                count.setText(R.string.achievement_unlocked_short);
                bar.setVisibility(View.GONE);
                state = getString(R.string.achievement_unlocked_short);
            } else if (a.hasProgress()) {
                count.setText(getString(R.string.fraction, a.getProgressCurrent(), a.getProgressTarget()));
                bar.setVisibility(View.VISIBLE);
                bar.setMax(a.getProgressTarget());
                bar.setProgress(a.getProgressCurrent());
                state = getString(R.string.cd_badge_progress, a.getProgressCurrent(), a.getProgressTarget());
            } else {
                count.setText(R.string.achievement_locked_short);
                bar.setVisibility(View.GONE);
                state = getString(R.string.achievement_locked_short);
            }
            row.setContentDescription(a.getName() + ". " + a.getDescription() + ". " + state);
            container.addView(row);
        }
        container.setVisibility(list.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void bindActivity(List<ActivityItem> items) {
        LinearLayout container = findViewById(R.id.ll_activity);
        container.removeAllViews();
        Clock clock = Clock.systemDefaultZone();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (ActivityItem item : items) {
            View row = inflater.inflate(R.layout.item_activity_row, container, false);
            ((ImageView) row.findViewById(R.id.iv_activity_icon)).setImageResource(activityIcon(item.getType()));
            ((TextView) row.findViewById(R.id.tv_activity_title)).setText(ProgressText.activityTitle(item));
            ((TextView) row.findViewById(R.id.tv_activity_time)).setText(
                    TimeFormat.relative(item.getCreatedAt(), clock.instant(), clock.getZone()));
            ((TextView) row.findViewById(R.id.tv_activity_detail)).setText(ProgressText.activityDetail(item));
            container.addView(row);
        }
        container.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
        findViewById(R.id.tv_activity_empty).setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private static int activityIcon(String type) {
        if (type == null) return R.drawable.ic_leaf;
        switch (type) {
            case ActivityItem.OUTDOOR_SESSION_FINISHED: return R.drawable.ic_sun;
            case ActivityItem.ACHIEVEMENT_UNLOCKED: return R.drawable.ic_sparkles;
            case ActivityItem.LEVEL_UP: return R.drawable.ic_trophy;
            case ActivityItem.CHALLENGE_JOINED: return R.drawable.ic_flag;
            case ActivityItem.QUEST_EXPIRED: return R.drawable.ic_clock;
            case ActivityItem.QUEST_COMPLETED: return R.drawable.ic_check;
            default: return R.drawable.ic_leaf;
        }
    }

    // ----- self-reported session timer -----

    private void bindSession(OutdoorSession session) {
        activeSession = session;
        TextView status = findViewById(R.id.tv_session_status);
        TextView timer = findViewById(R.id.tv_session_timer);
        TextView label = findViewById(R.id.tv_session_button);
        View button = findViewById(R.id.btn_session);
        ticker.removeCallbacks(tick);
        if (session != null && session.isActive()) {
            Clock clock = Clock.systemDefaultZone();
            status.setText(getString(R.string.session_running_since,
                    TimeFormat.deadline(session.getStartedAt(), clock.instant(), clock.getZone())));
            timer.setVisibility(View.VISIBLE);
            label.setText(R.string.session_stop);
            button.setContentDescription(getString(R.string.session_stop));
            updateTimer();
        } else {
            status.setText(R.string.session_idle);
            timer.setVisibility(View.GONE);
            label.setText(R.string.session_start);
            button.setContentDescription(getString(R.string.session_start));
        }
        setSessionBusy(false);
    }

    private void updateTimer() {
        if (activeSession == null || !activeSession.isActive()) return;
        long seconds = Duration.between(activeSession.getStartedAt(), Clock.systemUTC().instant()).getSeconds();
        ((TextView) findViewById(R.id.tv_session_timer)).setText(ProgressText.clock(seconds));
        ticker.postDelayed(tick, 1000);
    }

    private void setSessionBusy(boolean busy) {
        sessionBusy = busy;
        View button = findViewById(R.id.btn_session);
        button.setEnabled(!busy);
        button.setAlpha(busy ? 0.6f : 1f);
    }

    private void toggleSession() {
        if (sessionBusy) return;
        setSessionBusy(true);
        AppContainer c = TouchGrassApp.container(this);
        OutdoorSession running = activeSession != null && activeSession.isActive() ? activeSession : null;
        tasks.add(Tasks.run(() -> running == null ? c.progress.startSession() : c.progress.finishSession(running.getId()),
                new Tasks.Callback<OutdoorSession>() {
                    @Override public void onSuccess(OutdoorSession session) {
                        if (running != null && session.getCreditedMinutes() != null) {
                            int msg = session.isCapped() ? R.string.session_logged_capped : R.string.session_logged;
                            Toast.makeText(ProgressActivity.this,
                                    getString(msg, ProgressText.duration(session.getCreditedMinutes())), Toast.LENGTH_LONG).show();
                        }
                        bindSession(session.isActive() ? session : null);
                        load(); // refresh totals, chart and journey from the server
                    }

                    @Override public void onError(ApiException error) {
                        setSessionBusy(false);
                        if (error.isUnauthorized()) return;
                        if ("SESSION_ABANDONED".equals(error.getCode())) {
                            Toast.makeText(ProgressActivity.this, R.string.session_abandoned, Toast.LENGTH_LONG).show();
                            load();
                            return;
                        }
                        Toast.makeText(ProgressActivity.this, ErrorMessages.of(ProgressActivity.this, error),
                                Toast.LENGTH_LONG).show();
                    }
                }));
    }
}
