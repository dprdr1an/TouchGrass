package com.touchgrass.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.touchgrass.app.AppContainer;
import com.touchgrass.app.R;
import com.touchgrass.app.TouchGrassApp;
import com.touchgrass.app.adapter.MyQuestsAdapter;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.async.Task;
import com.touchgrass.app.async.TaskScope;
import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.model.CheckInResult;
import com.touchgrass.app.model.MyQuestsPage;
import com.touchgrass.app.model.UserQuest;
import com.touchgrass.app.util.ErrorMessages;
import com.touchgrass.app.util.Ui;

import java.time.Clock;

/** My Quests tab with Active / Completed / Expired tabs, all loaded from the server. */
public class MyQuestsFragment extends Fragment {

    private static final String STATE_TAB = "my_quests_tab";
    private static final int PAGE_SIZE = 50;
    private static final String[] STATUSES = {UserQuest.ACTIVE, UserQuest.COMPLETED, UserQuest.EXPIRED};

    private final int[] tabIds = {R.id.tab_active, R.id.tab_completed, R.id.tab_expired};
    private final int[] labelIds = {R.id.tab_active_label, R.id.tab_completed_label, R.id.tab_expired_label};
    private final int[] countIds = {R.id.tab_active_count, R.id.tab_completed_count, R.id.tab_expired_count};
    private final int[] indicatorIds = {R.id.tab_active_indicator, R.id.tab_completed_indicator, R.id.tab_expired_indicator};

    private final TaskScope tasks = new TaskScope();
    private View root;
    private MyQuestsAdapter adapter;
    private StateView state;
    private int currentTab = 0;
    private Task inFlight;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_my_quests, container, false);
        if (savedInstanceState != null) currentTab = savedInstanceState.getInt(STATE_TAB, 0);

        RecyclerView rv = root.findViewById(R.id.rv_my_quests);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new MyQuestsAdapter(this::checkIn, Clock.systemDefaultZone());
        rv.setAdapter(adapter);
        state = new StateView(root.findViewById(R.id.state_root), rv);

        for (int i = 0; i < tabIds.length; i++) {
            final int tab = i;
            root.findViewById(tabIds[i]).setOnClickListener(v -> {
                currentTab = tab;
                load();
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
        Ui.bindBell(root, tasks);
        load();
    }

    @Override
    public void onDestroyView() {
        tasks.cancelAll();
        super.onDestroyView();
    }

    private void highlightTabs() {
        int green = ContextCompat.getColor(requireContext(), R.color.green);
        int muted = ContextCompat.getColor(requireContext(), R.color.text_muted);
        for (int i = 0; i < tabIds.length; i++) {
            boolean selected = i == currentTab;
            ((TextView) root.findViewById(labelIds[i])).setTextColor(selected ? green : muted);
            ((TextView) root.findViewById(countIds[i])).setTextColor(selected ? green : muted);
            root.findViewById(indicatorIds[i]).setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
        }
        TextView section = root.findViewById(R.id.tv_section);
        section.setText(currentTab == 0 ? R.string.section_today
                : currentTab == 1 ? R.string.section_history : R.string.section_missed);
    }

    private void load() {
        highlightTabs();
        if (inFlight != null) inFlight.cancel();
        state.showLoading();
        final String status = STATUSES[currentTab];
        AppContainer c = TouchGrassApp.container(requireContext());
        inFlight = tasks.add(Tasks.run(() -> c.quests.myQuests(status, PAGE_SIZE), new Tasks.Callback<MyQuestsPage>() {
            @Override public void onSuccess(MyQuestsPage page) {
                int[] counts = {page.getActiveCount(), page.getCompletedCount(), page.getExpiredCount()};
                for (int i = 0; i < countIds.length; i++) {
                    ((TextView) root.findViewById(countIds[i])).setText(String.valueOf(counts[i]));
                }
                adapter.show(status, page.getItems());
                root.findViewById(R.id.tv_section).setVisibility(page.getItems().isEmpty() ? View.INVISIBLE : View.VISIBLE);
                if (page.getItems().isEmpty()) {
                    if (currentTab == 0) {
                        state.showMessage(getString(R.string.empty_active), getString(R.string.nav_explore),
                                () -> ((MainActivity) requireActivity()).selectTab(MainActivity.TAB_EXPLORE));
                    } else {
                        state.showEmpty(getString(currentTab == 1 ? R.string.empty_completed : R.string.empty_expired));
                    }
                } else {
                    state.showContent();
                }
            }

            @Override public void onError(ApiException error) {
                if (error.isUnauthorized()) return;
                state.showError(ErrorMessages.of(requireContext(), error), MyQuestsFragment.this::load);
            }
        }));
    }

    private void checkIn(UserQuest uq) {
        adapter.setPending(uq.getId(), true);
        AppContainer c = TouchGrassApp.container(requireContext());
        tasks.add(Tasks.run(() -> c.quests.checkIn(uq.getId()), new Tasks.Callback<CheckInResult>() {
            @Override public void onSuccess(CheckInResult result) {
                adapter.setPending(uq.getId(), false);
                Ui.showCheckInResult(requireContext(), result, null);
                load();
            }

            @Override public void onError(ApiException error) {
                adapter.setPending(uq.getId(), false);
                if (error.isUnauthorized()) return;
                Toast.makeText(requireContext(), ErrorMessages.checkInFailure(requireContext(), error), Toast.LENGTH_LONG).show();
                if (error.is("QUEST_EXPIRED")) load();
            }
        }));
    }
}
