package com.touchgrass.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.touchgrass.app.R;
import com.touchgrass.app.data.DataRepository;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.util.Ui;

/** Full details of one quest. Accept it, or Check In once it is active. */
public class QuestDetailActivity extends AppCompatActivity {

    public static final String EXTRA_QUEST_ID = "quest_id";

    private Quest quest;
    private TextView actionText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quest_detail);

        quest = DataRepository.get().getQuest(getIntent().getStringExtra(EXTRA_QUEST_ID));
        if (quest == null) {
            finish();
            return;
        }

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        ((ImageView) findViewById(R.id.iv_photo)).setImageResource(quest.getImageRes());
        ((TextView) findViewById(R.id.tv_category)).setText(quest.getCategory());
        ((TextView) findViewById(R.id.tv_xp)).setText(quest.getXpLabel());
        ((TextView) findViewById(R.id.tv_title)).setText(quest.getTitle());
        ((TextView) findViewById(R.id.tv_description)).setText(quest.getDescription());
        ((TextView) findViewById(R.id.tv_tip)).setText(quest.getTip());

        bindInfo(R.id.info_difficulty, R.drawable.ic_sparkles, R.string.label_difficulty, quest.getDifficulty());
        bindInfo(R.id.info_duration, R.drawable.ic_clock, R.string.label_duration, quest.getDurationLabel());
        bindInfo(R.id.info_location, R.drawable.ic_pin, R.string.label_location, quest.getLocation());
        bindInfo(R.id.info_deadline, R.drawable.ic_flag, R.string.label_deadline, quest.getDeadline());

        LinearLayout steps = findViewById(R.id.steps_container);
        LayoutInflater inflater = LayoutInflater.from(this);
        String[] stepTexts = quest.getSteps();
        for (int i = 0; i < stepTexts.length; i++) {
            View row = inflater.inflate(R.layout.item_mission_step, steps, false);
            ((TextView) row.findViewById(R.id.tv_step_number)).setText(String.valueOf(i + 1));
            ((TextView) row.findViewById(R.id.tv_step_text)).setText(stepTexts[i]);
            steps.addView(row);
        }

        actionText = findViewById(R.id.tv_action);
        ((TextView) findViewById(R.id.tv_action_xp)).setText(quest.getXpLabel());
        findViewById(R.id.btn_action).setOnClickListener(v -> onAction());
        bindAction();
    }

    private void bindInfo(int cardId, int iconRes, int labelRes, String value) {
        View card = findViewById(cardId);
        ((ImageView) card.findViewById(R.id.iv_info_icon)).setImageResource(iconRes);
        ((TextView) card.findViewById(R.id.tv_info_label)).setText(labelRes);
        ((TextView) card.findViewById(R.id.tv_info_value)).setText(value);
    }

    private void bindAction() {
        boolean active = DataRepository.get().isActive(quest.getId());
        actionText.setText(active ? R.string.check_in : R.string.accept_quest);
        actionText.setCompoundDrawablesRelativeWithIntrinsicBounds(
                active ? R.drawable.ic_pin_small : 0, 0, 0, 0);
    }

    private void onAction() {
        DataRepository repo = DataRepository.get();
        if (repo.isActive(quest.getId())) {
            Ui.checkIn(this, quest, this::finish);
        } else {
            repo.acceptQuest(quest.getId());
            Toast.makeText(this, R.string.quest_accepted, Toast.LENGTH_SHORT).show();
            bindAction();
        }
    }
}
