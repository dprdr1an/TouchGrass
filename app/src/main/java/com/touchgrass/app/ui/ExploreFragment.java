package com.touchgrass.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.touchgrass.app.R;
import com.touchgrass.app.adapter.QuestCardAdapter;
import com.touchgrass.app.data.DataRepository;
import com.touchgrass.app.data.FilterState;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.util.Ui;

import java.util.ArrayList;
import java.util.List;

/** Explore tab: search, quick category chips, and the filtered quest list. */
public class ExploreFragment extends Fragment {

    private View root;
    private EditText search;
    private LinearLayout chipRow;
    private QuestCardAdapter adapter;
    private final List<TextView> chips = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_explore, container, false);
        search = root.findViewById(R.id.et_search);
        chipRow = root.findViewById(R.id.chip_row);

        RecyclerView rv = root.findViewById(R.id.rv_quests);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new QuestCardAdapter(new ArrayList<>(), false);
        rv.setAdapter(adapter);

        root.findViewById(R.id.btn_filters).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), FiltersActivity.class)));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { refreshList(); }
        });

        buildChips();
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        Ui.bindBell(root);
        refreshChips();
        refreshList();
    }

    private void buildChips() {
        for (String category : FilterState.CATEGORIES) {
            TextView chip = new TextView(requireContext());
            chip.setText(category);
            chip.setTextSize(13);
            int h = Ui.dp(requireContext(), 16);
            int v = Ui.dp(requireContext(), 9);
            chip.setPadding(h, v, h, v);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(Ui.dp(requireContext(), 8));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(view -> {
                FilterState f = DataRepository.get().getFilters();
                // Tapping the selected chip again shows every category.
                f.category = category.equals(f.category) ? null : category;
                refreshChips();
                refreshList();
            });
            chips.add(chip);
            chipRow.addView(chip);
        }
    }

    private void refreshChips() {
        String selected = DataRepository.get().getFilters().category;
        for (TextView chip : chips) {
            Ui.styleChip(chip, chip.getText().toString().equals(selected));
        }
    }

    private void refreshList() {
        DataRepository repo = DataRepository.get();
        List<Quest> results = repo.search(repo.getFilters(), search.getText().toString());
        adapter.setQuests(results);
        TextView count = root.findViewById(R.id.tv_count);
        count.setText(results.size() == 1 ? getString(R.string.quest_count_one)
                : getString(R.string.quest_count, results.size()));
        root.findViewById(R.id.tv_empty).setVisibility(results.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
