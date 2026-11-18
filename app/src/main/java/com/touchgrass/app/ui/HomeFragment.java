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

import com.touchgrass.app.R;
import com.touchgrass.app.adapter.QuestCardAdapter;
import com.touchgrass.app.data.DataRepository;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.util.Ui;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Home tab: greeting, level progress, recommended quests and the next active quest. */
public class HomeFragment extends Fragment {

    private View root;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_home, container, false);

        RecyclerView rv = root.findViewById(R.id.rv_recommended);
        rv.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        rv.setAdapter(new QuestCardAdapter(DataRepository.get().getRecommended(), true));

        root.findViewById(R.id.tv_see_all).setOnClickListener(v -> main().selectTab(MainActivity.TAB_EXPLORE));
        root.findViewById(R.id.avatar_container).setOnClickListener(v -> main().selectTab(MainActivity.TAB_PROFILE));
        root.findViewById(R.id.card_level).setOnClickListener(v -> main().selectTab(MainActivity.TAB_PROFILE));
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        bind();
    }

    private MainActivity main() {
        return (MainActivity) requireActivity();
    }

    private void bind() {
        DataRepository repo = DataRepository.get();

        TextView date = root.findViewById(R.id.tv_date);
        date.setText(new SimpleDateFormat("EEEE, MMMM d", Locale.US).format(new Date()));
        ((TextView) root.findViewById(R.id.tv_greeting)).setText(getString(R.string.greeting, repo.getFirstName()));
        ((TextView) root.findViewById(R.id.tv_avatar)).setText(repo.getInitial());

        ((TextView) root.findViewById(R.id.tv_level_number)).setText(String.valueOf(repo.getLevel()));
        ((TextView) root.findViewById(R.id.tv_level_title)).setText(repo.getLevelTitle());
        String level = getString(R.string.level_label, repo.getLevel());
        ((TextView) root.findViewById(R.id.tv_level_name)).setText(level);
        ((TextView) root.findViewById(R.id.tv_level_small)).setText(level);
        ((TextView) root.findViewById(R.id.tv_streak)).setText(String.valueOf(repo.getStreakDays()));
        ((TextView) root.findViewById(R.id.tv_xp)).setText(getString(R.string.xp_progress,
                Ui.number(repo.getXpIntoLevel()), Ui.number(repo.getXpPerLevel())));
        ProgressBar progress = root.findViewById(R.id.progress_xp);
        progress.setMax(repo.getXpPerLevel());
        progress.setProgress(repo.getXpIntoLevel());

        // Up next: the first active quest, or a nudge to explore.
        TextView upTitle = root.findViewById(R.id.tv_up_next_title);
        TextView upSub = root.findViewById(R.id.tv_up_next_sub);
        TextView upXp = root.findViewById(R.id.tv_up_next_xp);
        View card = root.findViewById(R.id.card_up_next);
        List<Quest> active = repo.getActiveQuests();
        if (active.isEmpty()) {
            upTitle.setText(R.string.up_next_empty_title);
            upSub.setText(R.string.up_next_empty_sub);
            upXp.setVisibility(View.GONE);
            card.setOnClickListener(v -> main().selectTab(MainActivity.TAB_EXPLORE));
        } else {
            Quest next = active.get(0);
            upTitle.setText(next.getTitle());
            upSub.setText(next.getDeadline().replace(", ", " · "));
            upXp.setVisibility(View.VISIBLE);
            upXp.setText(next.getXpLabel());
            card.setOnClickListener(v -> Ui.openQuest(requireContext(), next.getId()));
        }
    }
}
