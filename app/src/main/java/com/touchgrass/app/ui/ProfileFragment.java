package com.touchgrass.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.touchgrass.app.R;
import com.touchgrass.app.adapter.AchievementAdapter;
import com.touchgrass.app.data.DataRepository;
import com.touchgrass.app.model.Achievement;
import com.touchgrass.app.model.HistoryEntry;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.util.Ui;

import java.util.List;

/** Profile tab: level, stats, badges and the latest completed quest. */
public class ProfileFragment extends Fragment {

    private View root;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_profile, container, false);

        LinearLayout row = root.findViewById(R.id.achievements_row);
        List<Achievement> achievements = DataRepository.get().getAchievements();
        for (int i = 0; i < 4 && i < achievements.size(); i++) {
            View tile = inflater.inflate(R.layout.item_achievement, row, false);
            AchievementAdapter.bind(tile, achievements.get(i), false);
            tile.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tile.setOnClickListener(v -> openAchievements());
            row.addView(tile);
        }
        root.findViewById(R.id.tv_view_all).setOnClickListener(v -> openAchievements());

        root.findViewById(R.id.btn_logout).setOnClickListener(v -> {
            Intent i = new Intent(requireContext(), WelcomeActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
        });
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        bind();
    }

    private void openAchievements() {
        startActivity(new Intent(requireContext(), AchievementsActivity.class));
    }

    private void bind() {
        DataRepository repo = DataRepository.get();
        Ui.bindBell(root);

        ((TextView) root.findViewById(R.id.tv_avatar)).setText(repo.getInitial());
        ((TextView) root.findViewById(R.id.tv_level_badge)).setText(String.valueOf(repo.getLevel()));
        ((TextView) root.findViewById(R.id.tv_name)).setText(repo.getFullName());
        ((TextView) root.findViewById(R.id.tv_member)).setText(getString(R.string.member_since, repo.getMemberSince()));
        ((TextView) root.findViewById(R.id.tv_level_banner)).setText(
                getString(R.string.level_banner, repo.getLevel(), repo.getLevelTitle()));
        ((TextView) root.findViewById(R.id.tv_total_xp)).setText(getString(R.string.xp_total, Ui.number(repo.getTotalXp())));
        ProgressBar progress = root.findViewById(R.id.progress_xp);
        progress.setMax(repo.getXpPerLevel());
        progress.setProgress(repo.getXpIntoLevel());

        ((TextView) root.findViewById(R.id.tv_stat_streak)).setText(String.valueOf(repo.getStreakDays()));
        ((TextView) root.findViewById(R.id.tv_stat_offline)).setText(getString(R.string.offline_hours, repo.getOfflineHours()));
        ((TextView) root.findViewById(R.id.tv_stat_quests)).setText(String.valueOf(repo.getQuestsDone()));

        View recentCard = root.findViewById(R.id.card_recent_win);
        List<HistoryEntry> completed = repo.getCompleted();
        if (completed.isEmpty()) {
            recentCard.setVisibility(View.GONE);
        } else {
            HistoryEntry latest = completed.get(0);
            Quest q = repo.getQuest(latest.getQuestId());
            recentCard.setVisibility(View.VISIBLE);
            ((TextView) root.findViewById(R.id.tv_recent_title)).setText(q.getTitle());
            ((TextView) root.findViewById(R.id.tv_recent_sub)).setText(
                    getString(R.string.recent_win_sub, latest.getWhenLabel(), q.getXp()));
            recentCard.setOnClickListener(v -> Ui.openQuest(requireContext(), q.getId()));
        }
    }
}
