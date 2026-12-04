package com.touchgrass.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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

import com.touchgrass.app.AppContainer;
import com.touchgrass.app.R;
import com.touchgrass.app.TouchGrassApp;
import com.touchgrass.app.adapter.QuestCardAdapter;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.async.Task;
import com.touchgrass.app.async.TaskScope;
import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.data.FilterState;
import com.touchgrass.app.model.Page;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.util.ErrorMessages;
import com.touchgrass.app.util.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Explore tab: search, quick category chips, and the quest list. Filtering and the result
 * count happen on the server.
 */
public class ExploreFragment extends Fragment {

    /** The catalog is small; one page covers it. The server reports the true total either way. */
    static final int PAGE_SIZE = 50;
    private static final long SEARCH_DEBOUNCE_MS = 300;

    private final TaskScope tasks = new TaskScope();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable searchRunnable = this::load;
    private final List<TextView> chips = new ArrayList<>();

    private View root;
    private EditText search;
    private LinearLayout chipRow;
    private QuestCardAdapter adapter;
    private StateView state;
    private TextView count;
    private Task inFlight;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_explore, container, false);
        search = root.findViewById(R.id.et_search);
        chipRow = root.findViewById(R.id.chip_row);
        count = root.findViewById(R.id.tv_count);

        RecyclerView rv = root.findViewById(R.id.rv_quests);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new QuestCardAdapter(false);
        rv.setAdapter(adapter);
        state = new StateView(root.findViewById(R.id.state_root), rv, true);

        root.findViewById(R.id.btn_nearby_places).setOnClickListener(v ->
                startActivity(NearbyPlacesActivity.intent(requireContext())));
        root.findViewById(R.id.btn_filters).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), FiltersActivity.class)));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                handler.removeCallbacks(searchRunnable);
                handler.postDelayed(searchRunnable, SEARCH_DEBOUNCE_MS);
            }
        });

        buildChips();
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        Ui.bindBell(root, tasks);
        refreshChips();
        load();
    }

    @Override
    public void onDestroyView() {
        handler.removeCallbacks(searchRunnable);
        tasks.cancelAll();
        super.onDestroyView();
    }

    private FilterState filters() {
        return TouchGrassApp.container(requireContext()).filters;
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
                FilterState f = filters();
                // Tapping the selected chip again shows every category.
                f.category = category.equals(f.category) ? null : category;
                refreshChips();
                load();
            });
            chips.add(chip);
            chipRow.addView(chip);
        }
    }

    private void refreshChips() {
        String selected = filters().category;
        for (TextView chip : chips) {
            Ui.styleChip(chip, chip.getText().toString().equals(selected));
        }
    }

    private void load() {
        if (inFlight != null) inFlight.cancel(); // only the latest search may update the list
        state.showLoading();
        count.setText("");
        AppContainer c = TouchGrassApp.container(requireContext());
        FilterState snapshot = c.filters.copy();
        String query = search.getText().toString();
        inFlight = tasks.add(Tasks.run(() -> c.quests.search(snapshot, query, PAGE_SIZE), new Tasks.Callback<Page<Quest>>() {
            @Override public void onSuccess(Page<Quest> page) {
                adapter.setQuests(page.getItems());
                int total = page.getTotal();
                count.setText(total == 1 ? getString(R.string.quest_count_one) : getString(R.string.quest_count, total));
                if (page.getItems().isEmpty()) state.showEmpty(getString(R.string.explore_empty));
                else state.showContent();
            }

            @Override public void onError(ApiException error) {
                if (error.isUnauthorized()) return;
                state.showError(ErrorMessages.of(requireContext(), error), ExploreFragment.this::load);
            }
        }));
    }
}
