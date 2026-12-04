package com.touchgrass.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.touchgrass.app.AppContainer;
import com.touchgrass.app.R;
import com.touchgrass.app.TouchGrassApp;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.async.TaskScope;
import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.model.CheckInResult;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.model.QuestDetail;
import com.touchgrass.app.model.UserQuest;
import com.touchgrass.app.util.ErrorMessages;
import com.touchgrass.app.util.Icons;
import com.touchgrass.app.util.TimeFormat;
import com.touchgrass.app.util.Ui;

import java.time.Clock;
import java.time.Instant;

/** Full details of one quest. Accept it, then Check In while it is active. */
public class QuestDetailActivity extends AppCompatActivity {

    public static final String EXTRA_QUEST_ID = "quest_id";

    private final TaskScope tasks = new TaskScope();
    private String questId;
    private Quest quest;
    /** The user's active assignment for this quest, or null. */
    private String activeAssignmentId;
    private Instant activeDueAt;
    private boolean busy;
    /** Set once the server confirms the check-in; never set optimistically. */
    private boolean completed;

    private StateView state;
    private TextView actionText;
    private View actionButton;
    private View actionProgress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quest_detail);

        questId = getIntent().getStringExtra(EXTRA_QUEST_ID);
        if (questId == null) {
            finish();
            return;
        }
        state = new StateView(findViewById(R.id.state_root), findViewById(R.id.detail_content));
        actionText = findViewById(R.id.tv_action);
        actionButton = findViewById(R.id.btn_action);
        actionProgress = findViewById(R.id.action_progress);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_state_back).setOnClickListener(v -> finish());
        actionButton.setOnClickListener(v -> onAction());
        load();
    }

    @Override
    protected void onDestroy() {
        tasks.cancelAll();
        super.onDestroy();
    }

    private void load() {
        state.showLoading();
        findViewById(R.id.btn_state_back).setVisibility(View.VISIBLE);
        AppContainer c = TouchGrassApp.container(this);
        tasks.add(Tasks.run(() -> c.quests.detail(questId), new Tasks.Callback<QuestDetail>() {
            @Override public void onSuccess(QuestDetail detail) {
                bind(detail);
                findViewById(R.id.btn_state_back).setVisibility(View.GONE);
                state.showContent();
            }

            @Override public void onError(ApiException error) {
                if (error.isUnauthorized()) return;
                if (error.is("NOT_FOUND")) {
                    state.showEmpty(getString(R.string.quest_not_found));
                } else {
                    state.showError(ErrorMessages.of(QuestDetailActivity.this, error), QuestDetailActivity.this::load);
                }
            }
        }));
    }

    private void bind(QuestDetail detail) {
        quest = detail.getQuest();
        activeAssignmentId = detail.getActiveAssignmentId();
        activeDueAt = detail.getActiveDueAt();

        ((ImageView) findViewById(R.id.iv_photo)).setImageResource(Icons.questPhoto(quest.getImageKey()));
        ((TextView) findViewById(R.id.tv_category)).setText(quest.getCategory());
        ((TextView) findViewById(R.id.tv_xp)).setText(quest.getXpLabel());
        ((TextView) findViewById(R.id.tv_title)).setText(quest.getTitle());
        ((TextView) findViewById(R.id.tv_description)).setText(quest.getDescription());
        ((TextView) findViewById(R.id.tv_tip)).setText(quest.getTip());

        bindInfo(R.id.info_difficulty, R.drawable.ic_sparkles, R.string.label_difficulty, quest.getDifficulty());
        bindInfo(R.id.info_duration, R.drawable.ic_clock, R.string.label_duration, quest.getDurationLabel());
        bindInfo(R.id.info_location, R.drawable.ic_pin, R.string.label_location, quest.getLocation());
        bindDeadline();

        LinearLayout steps = findViewById(R.id.steps_container);
        steps.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < detail.getSteps().size(); i++) {
            View row = inflater.inflate(R.layout.item_mission_step, steps, false);
            ((TextView) row.findViewById(R.id.tv_step_number)).setText(String.valueOf(i + 1));
            ((TextView) row.findViewById(R.id.tv_step_text)).setText(detail.getSteps().get(i));
            steps.addView(row);
        }

        ((TextView) findViewById(R.id.tv_action_xp)).setText(quest.getXpLabel());
        bindAction();
    }

    /** Your real deadline once accepted; otherwise what accepting would give you. */
    private void bindDeadline() {
        String value;
        if (activeDueAt != null) {
            Clock clock = Clock.systemDefaultZone();
            value = TimeFormat.deadline(activeDueAt, clock.instant(), clock.getZone());
        } else if (quest.getCompletionWindowHours() != null) {
            value = getString(R.string.deadline_window, quest.getCompletionWindowHours());
        } else {
            value = getString(R.string.deadline_end_of_day);
        }
        bindInfo(R.id.info_deadline, R.drawable.ic_flag, R.string.label_deadline, value);
    }

    private void bindInfo(int cardId, int iconRes, int labelRes, String value) {
        View card = findViewById(cardId);
        ((ImageView) card.findViewById(R.id.iv_info_icon)).setImageResource(iconRes);
        ((TextView) card.findViewById(R.id.tv_info_label)).setText(labelRes);
        ((TextView) card.findViewById(R.id.tv_info_value)).setText(value);
    }

    private void bindAction() {
        boolean active = activeAssignmentId != null;
        if (completed) {
            // The server confirmed completion: this screen is done; it closes when the dialog does.
            actionText.setText(R.string.quest_completed_button);
            actionText.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_check_small, 0, 0, 0);
            actionProgress.setVisibility(View.GONE);
            actionButton.setEnabled(false);
            return;
        }
        actionText.setText(busy ? getString(R.string.working)
                : getString(active ? R.string.check_in : R.string.accept_quest));
        actionText.setCompoundDrawablesRelativeWithIntrinsicBounds(active && !busy ? R.drawable.ic_pin_small : 0, 0, 0, 0);
        actionProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        actionButton.setEnabled(!busy);
    }

    private void setBusy(boolean value) {
        busy = value;
        bindAction();
    }

    private void onAction() {
        if (busy || completed || quest == null) return;
        setBusy(true);
        AppContainer c = TouchGrassApp.container(this);
        if (activeAssignmentId == null) {
            tasks.add(Tasks.run(() -> c.quests.accept(quest.getId()), new Tasks.Callback<UserQuest>() {
                @Override public void onSuccess(UserQuest uq) {
                    activeAssignmentId = uq.getId();
                    activeDueAt = uq.getDueAt();
                    setBusy(false);
                    bindDeadline();
                    Toast.makeText(QuestDetailActivity.this, R.string.quest_accepted, Toast.LENGTH_SHORT).show();
                }

                @Override public void onError(ApiException error) {
                    setBusy(false);
                    showError(error);
                }
            }));
        } else {
            String assignmentId = activeAssignmentId;
            tasks.add(Tasks.run(() -> c.quests.checkIn(assignmentId), new Tasks.Callback<CheckInResult>() {
                @Override public void onSuccess(CheckInResult result) {
                    // Only a server-confirmed result marks the quest complete. Home, My Quests,
                    // Profile, Progress and the bell reload from the server when shown again.
                    activeAssignmentId = null;
                    activeDueAt = null;
                    completed = true;
                    setBusy(false);
                    Ui.showCheckInResult(QuestDetailActivity.this, result, QuestDetailActivity.this::finish);
                }

                @Override public void onError(ApiException error) {
                    // The quest stays active and the button stays "Check In", so the user can retry;
                    // a retry after a lost response is safe (the server replays, never re-awards).
                    setBusy(false);
                    if (!error.isUnauthorized()) {
                        Toast.makeText(QuestDetailActivity.this, ErrorMessages.checkInFailure(QuestDetailActivity.this, error),
                                Toast.LENGTH_LONG).show();
                    }
                    if (error.is("QUEST_EXPIRED")) load();
                }
            }));
        }
    }

    private void showError(ApiException error) {
        if (error.isUnauthorized()) return;
        Toast.makeText(this, ErrorMessages.of(this, error), Toast.LENGTH_LONG).show();
    }
}
