package com.touchgrass.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.touchgrass.app.R;
import com.touchgrass.app.adapter.MyQuestsAdapter;
import com.touchgrass.app.data.DataRepository;
import com.touchgrass.app.util.Ui;

/** My Quests tab with Active / Completed / Expired tabs. */
public class MyQuestsFragment extends Fragment {

    private static final String STATE_TAB = "my_quests_tab";
    private static final int ACTIVE = 0, COMPLETED = 1, EXPIRED = 2;

    private final int[] tabIds = {R.id.tab_active, R.id.tab_completed, R.id.tab_expired};
    private final int[] labelIds = {R.id.tab_active_label, R.id.tab_completed_label, R.id.tab_expired_label};
    private final int[] countIds = {R.id.tab_active_count, R.id.tab_completed_count, R.id.tab_expired_count};
    private final int[] indicatorIds = {R.id.tab_active_indicator, R.id.tab_completed_indicator, R.id.tab_expired_indicator};

    private View root;
    private MyQuestsAdapter adapter;
    private int currentTab = ACTIVE;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_my_quests, container, false);
        if (savedInstanceState != null) {
            currentTab = savedInstanceState.getInt(STATE_TAB, ACTIVE);
        }

        RecyclerView rv = root.findViewById(R.id.rv_my_quests);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new MyQuestsAdapter(quest -> Ui.checkIn(requireActivity(), quest, this::refresh));
        rv.setAdapter(adapter);

        for (int i = 0; i < tabIds.length; i++) {
            final int tab = i;
            root.findViewById(tabIds[i]).setOnClickListener(v -> {
                currentTab = tab;
                refresh();
            });
        }
        return root;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, currentTab);
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        if (root == null) return;
        DataRepository repo = DataRepository.get();
        Ui.bindBell(root);

        int[] counts = {repo.getActiveQuests().size(), repo.getCompleted().size(), repo.getExpired().size()};
        int green = ContextCompat.getColor(requireContext(), R.color.green);
        int muted = ContextCompat.getColor(requireContext(), R.color.text_muted);
        for (int i = 0; i < tabIds.length; i++) {
            boolean selected = i == currentTab;
            TextView label = root.findViewById(labelIds[i]);
            TextView count = root.findViewById(countIds[i]);
            label.setTextColor(selected ? green : muted);
            count.setTextColor(selected ? green : muted);
            count.setText(String.valueOf(counts[i]));
            root.findViewById(indicatorIds[i]).setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
        }

        TextView section = root.findViewById(R.id.tv_section);
        TextView empty = root.findViewById(R.id.tv_empty);
        int itemCount;
        switch (currentTab) {
            case COMPLETED:
                section.setText(R.string.section_history);
                empty.setText(R.string.empty_completed);
                adapter.showHistory(repo.getCompleted(), MyQuestsAdapter.Mode.COMPLETED);
                itemCount = counts[COMPLETED];
                break;
            case EXPIRED:
                section.setText(R.string.section_missed);
                empty.setText(R.string.empty_expired);
                adapter.showHistory(repo.getExpired(), MyQuestsAdapter.Mode.EXPIRED);
                itemCount = counts[EXPIRED];
                break;
            default:
                section.setText(R.string.section_today);
                empty.setText(R.string.empty_active);
                adapter.showActive(repo.getActiveQuests());
                itemCount = counts[ACTIVE];
                break;
        }
        empty.setVisibility(itemCount == 0 ? View.VISIBLE : View.GONE);
        section.setVisibility(itemCount == 0 ? View.INVISIBLE : View.VISIBLE);
    }
}
