package com.touchgrass.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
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
import com.touchgrass.app.async.TaskScope;
import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.model.MyQuestsPage;
import com.touchgrass.app.model.Page;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.model.UserProfile;
import com.touchgrass.app.model.UserQuest;
import com.touchgrass.app.model.UserStats;
import com.touchgrass.app.util.ErrorMessages;
import com.touchgrass.app.util.TimeFormat;
import com.touchgrass.app.util.Ui;

import java.text.SimpleDateFormat;
import java.time.Clock;
import java.util.Date;
import java.util.Locale;

/** Home tab: greeting, level progress, recommended quests and the next active quest. */
public class HomeFragment extends Fragment {

    private static final int RECOMMENDED_COUNT = 5;

    private final TaskScope tasks = new TaskScope();
    private View root;
    private StateView state;
    private QuestCardAdapter recommendedAdapter;

    // Results of the three parallel loads.
    private UserProfile profile;
    private Page<Quest> recommended;
    private MyQuestsPage active;
    private ApiException failure;
    private int pending;
    private boolean loadedOnce;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_home, container, false);
        state = new StateView(root.findViewById(R.id.state_root), root.findViewById(R.id.home_content));

        RecyclerView rv = root.findViewById(R.id.rv_recommended);
        rv.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        recommendedAdapter = new QuestCardAdapter(true);
        rv.setAdapter(recommendedAdapter);

        root.findViewById(R.id.tv_see_all).setOnClickListener(v -> main().selectTab(MainActivity.TAB_EXPLORE));
        root.findViewById(R.id.avatar_container).setOnClickListener(v -> main().selectTab(MainActivity.TAB_PROFILE));
        root.findViewById(R.id.card_level).setOnClickListener(v -> main().selectTab(MainActivity.TAB_PROFILE));
        root.findViewById(R.id.card_progress_shortcut).setOnClickListener(v ->
                startActivity(new android.content.Intent(requireContext(), ProgressActivity.class)));
        root.findViewById(R.id.card_challenges_shortcut).setOnClickListener(v ->
                startActivity(ChallengesActivity.intent(requireContext())));
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        load();
    }

    @Override
    public void onDestroyView() {
        tasks.cancelAll();
        super.onDestroyView();
    }

    private MainActivity main() {
        return (MainActivity) requireActivity();
    }

    private void load() {
        // First load shows a spinner; later refreshes (e.g. returning from a check-in) keep
        // the current content visible until fresh data arrives.
        if (!loadedOnce) state.showLoading();
        tasks.cancelAll();
        failure = null;
        pending = 3;
        AppContainer c = TouchGrassApp.container(requireContext());
        tasks.add(Tasks.run(c.profile::profile, callback(v -> profile = v)));
        tasks.add(Tasks.run(() -> c.quests.recommended(RECOMMENDED_COUNT), callback(v -> recommended = v)));
        tasks.add(Tasks.run(() -> c.quests.myQuests(UserQuest.ACTIVE, 1), callback(v -> active = v)));
    }

    private interface Setter<T> {
        void set(T value);
    }

    private <T> Tasks.Callback<T> callback(Setter<T> setter) {
        return new Tasks.Callback<T>() {
            @Override public void onSuccess(T value) {
                setter.set(value);
                done();
            }

            @Override public void onError(ApiException error) {
                if (failure == null) failure = error;
                done();
            }
        };
    }

    private void done() {
        if (--pending > 0) return;
        if (failure != null) {
            if (failure.isUnauthorized()) return; // the app is already returning to sign-in
            state.showError(ErrorMessages.of(requireContext(), failure), this::load);
            return;
        }
        loadedOnce = true;
        bind();
        state.showContent();
    }

    private void bind() {
        TextView date = root.findViewById(R.id.tv_date);
        date.setText(new SimpleDateFormat("EEEE, MMMM d", Locale.US).format(new Date()));
        ((TextView) root.findViewById(R.id.tv_greeting)).setText(getString(R.string.greeting, profile.getFirstName()));
        ((TextView) root.findViewById(R.id.tv_avatar)).setText(profile.getInitial());

        UserStats s = profile.getStats();
        ((TextView) root.findViewById(R.id.tv_level_number)).setText(String.valueOf(s.getLevel()));
        ((TextView) root.findViewById(R.id.tv_level_title)).setText(s.getLevelTitle());
        String level = getString(R.string.level_label, s.getLevel());
        ((TextView) root.findViewById(R.id.tv_level_name)).setText(level);
        ((TextView) root.findViewById(R.id.tv_level_small)).setText(level);
        ((TextView) root.findViewById(R.id.tv_streak)).setText(String.valueOf(s.getStreakDays()));
        ((TextView) root.findViewById(R.id.tv_xp)).setText(getString(R.string.xp_progress,
                Ui.number(s.getXpIntoLevel()), Ui.number(s.getXpPerLevel())));
        ProgressBar progress = root.findViewById(R.id.progress_xp);
        progress.setMax(s.getXpPerLevel());
        progress.setProgress(s.getXpIntoLevel());

        recommendedAdapter.setQuests(recommended.getItems());
        root.findViewById(R.id.tv_recommended_empty)
                .setVisibility(recommended.getItems().isEmpty() ? View.VISIBLE : View.GONE);

        // Up next: the active quest with the nearest deadline, or a nudge to explore.
        TextView upTitle = root.findViewById(R.id.tv_up_next_title);
        TextView upSub = root.findViewById(R.id.tv_up_next_sub);
        TextView upXp = root.findViewById(R.id.tv_up_next_xp);
        View card = root.findViewById(R.id.card_up_next);
        if (active.getItems().isEmpty()) {
            upTitle.setText(R.string.up_next_empty_title);
            upSub.setText(R.string.up_next_empty_sub);
            upXp.setVisibility(View.GONE);
            card.setOnClickListener(v -> main().selectTab(MainActivity.TAB_EXPLORE));
        } else {
            UserQuest next = active.getItems().get(0);
            Clock clock = Clock.systemDefaultZone();
            upTitle.setText(next.getQuest().getTitle());
            upSub.setText(getString(R.string.up_next_due, TimeFormat.deadline(next.getDueAt(), clock.instant(), clock.getZone())));
            upXp.setVisibility(View.VISIBLE);
            upXp.setText(next.getQuest().getXpLabel());
            card.setOnClickListener(v -> Ui.openQuest(requireContext(), next.getQuest().getId()));
        }
    }
}
