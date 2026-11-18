package com.touchgrass.app.ui;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.touchgrass.app.R;
import com.touchgrass.app.data.DataRepository;
import com.touchgrass.app.data.FilterState;
import com.touchgrass.app.util.FlowLayout;
import com.touchgrass.app.util.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Edits a draft copy of the Explore filters. "Show N quests" applies it;
 * the back button discards it.
 */
public class FiltersActivity extends AppCompatActivity {

    /** Reads and writes one filter section of the draft. */
    private interface Section {
        String get();
        void set(String value);
    }

    private FilterState draft;
    private TextView showText;
    private final List<Runnable> refreshers = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_filters);

        draft = DataRepository.get().getFilters().copy();
        showText = findViewById(R.id.tv_show);

        buildSection(R.id.flow_category, FilterState.CATEGORIES, true, new Section() {
            public String get() { return draft.category; }
            public void set(String value) { draft.category = value; }
        });
        buildSection(R.id.flow_difficulty, FilterState.DIFFICULTIES, false, new Section() {
            public String get() { return draft.difficulty; }
            public void set(String value) { draft.difficulty = value; }
        });
        buildSection(R.id.flow_duration, FilterState.DURATIONS, true, new Section() {
            public String get() { return draft.duration; }
            public void set(String value) { draft.duration = value; }
        });
        buildSection(R.id.flow_location, FilterState.LOCATIONS, false, new Section() {
            public String get() { return draft.location; }
            public void set(String value) { draft.location = value; }
        });
        buildSection(R.id.flow_activity, FilterState.ACTIVITY_TYPES, false, new Section() {
            public String get() { return draft.activityType; }
            public void set(String value) { draft.activityType = value; }
        });

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.tv_clear_all).setOnClickListener(v -> {
            draft.clear();
            refreshAll();
        });
        findViewById(R.id.btn_show).setOnClickListener(v -> {
            FilterState live = DataRepository.get().getFilters();
            live.category = draft.category;
            live.difficulty = draft.difficulty;
            live.duration = draft.duration;
            live.location = draft.location;
            live.activityType = draft.activityType;
            finish();
        });
        refreshAll();
    }

    /**
     * @param optional true if tapping the selected chip again clears the section (means "any").
     */
    private void buildSection(int flowId, String[] options, boolean optional, Section section) {
        FlowLayout flow = findViewById(flowId);
        List<TextView> chips = new ArrayList<>();
        int padH = Ui.dp(this, 14);
        int padV = Ui.dp(this, 10);
        for (String option : options) {
            TextView chip = new TextView(this);
            chip.setText(option);
            chip.setTextSize(14);
            chip.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            chip.setPadding(padH, padV, padH, padV);
            chip.setCompoundDrawablePadding(Ui.dp(this, 6));
            chip.setCompoundDrawableTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(this, R.color.green_dark)));
            chip.setOnClickListener(v -> {
                if (option.equals(section.get())) {
                    if (optional) section.set(null);
                } else {
                    section.set(option);
                }
                refreshAll();
            });
            chips.add(chip);
            flow.addView(chip);
        }
        refreshers.add(() -> {
            for (TextView chip : chips) {
                Ui.styleFilterChip(chip, chip.getText().toString().equals(section.get()));
            }
        });
    }

    private void refreshAll() {
        for (Runnable r : refreshers) {
            r.run();
        }
        int count = DataRepository.get().count(draft);
        showText.setText(count == 1 ? getString(R.string.show_quest_one) : getString(R.string.show_quests, count));
    }
}
