package com.touchgrass.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.touchgrass.app.AppContainer;
import com.touchgrass.app.R;
import com.touchgrass.app.TouchGrassApp;
import com.touchgrass.app.adapter.AchievementAdapter;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.async.TaskScope;
import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.model.Achievement;
import com.touchgrass.app.model.ActivityItem;
import com.touchgrass.app.model.UserProfile;
import com.touchgrass.app.model.UserStats;
import com.touchgrass.app.util.ErrorMessages;
import com.touchgrass.app.util.TimeFormat;
import com.touchgrass.app.util.Ui;

import java.time.Clock;
import java.util.List;

/** Profile tab: level, stats, badges and the latest completed quest, all from the server. */
public class ProfileFragment extends Fragment {

    /** Everything the Profile screen shows, loaded in one background task. */
    private static final class ProfileData {
        UserProfile profile;
        List<Achievement> achievements;
        ActivityItem recentWin;
    }

    private final TaskScope tasks = new TaskScope();
    private View root;
    private StateView state;
    private boolean loadedOnce;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_profile, container, false);
        state = new StateView(root.findViewById(R.id.state_root), root.findViewById(R.id.profile_content));
        root.findViewById(R.id.tv_view_all).setOnClickListener(v -> openAchievements());
        root.findViewById(R.id.card_progress_link).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ProgressActivity.class)));
        root.findViewById(R.id.btn_logout).setOnClickListener(v -> logOut());
        root.findViewById(R.id.btn_delete_account).setOnClickListener(v -> confirmDelete());
        return root;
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

    private void openAchievements() {
        startActivity(new Intent(requireContext(), AchievementsActivity.class));
    }

    private void load() {
        if (!loadedOnce) state.showLoading();
        AppContainer c = TouchGrassApp.container(requireContext());
        tasks.add(Tasks.run(() -> {
            ProfileData data = new ProfileData();
            data.profile = c.profile.profile();
            data.achievements = c.profile.achievements();
            for (ActivityItem item : c.profile.recentActivity(20)) {
                if (ActivityItem.QUEST_COMPLETED.equals(item.getType())) {
                    data.recentWin = item;
                    break;
                }
            }
            return data;
        }, new Tasks.Callback<ProfileData>() {
            @Override public void onSuccess(ProfileData data) {
                loadedOnce = true;
                bind(data);
                state.showContent();
            }

            @Override public void onError(ApiException error) {
                if (error.isUnauthorized()) return;
                state.showError(ErrorMessages.of(requireContext(), error), ProfileFragment.this::load);
            }
        }));
    }

    private void bind(ProfileData data) {
        UserProfile p = data.profile;
        UserStats s = p.getStats();
        Clock clock = Clock.systemDefaultZone();

        ((TextView) root.findViewById(R.id.tv_avatar)).setText(p.getInitial());
        ((TextView) root.findViewById(R.id.tv_level_badge)).setText(String.valueOf(s.getLevel()));
        ((TextView) root.findViewById(R.id.tv_name)).setText(p.getFullName());
        ((TextView) root.findViewById(R.id.tv_member)).setText(
                getString(R.string.member_since, TimeFormat.monthYear(p.getCreatedAt(), clock.getZone())));
        ((TextView) root.findViewById(R.id.tv_level_banner)).setText(
                getString(R.string.level_banner, s.getLevel(), s.getLevelTitle()));
        ((TextView) root.findViewById(R.id.tv_total_xp)).setText(getString(R.string.xp_total, Ui.number(s.getTotalXp())));
        ProgressBar progress = root.findViewById(R.id.progress_xp);
        progress.setMax(s.getXpPerLevel());
        progress.setProgress(s.getXpIntoLevel());

        ((TextView) root.findViewById(R.id.tv_stat_streak)).setText(String.valueOf(s.getStreakDays()));
        ((TextView) root.findViewById(R.id.tv_stat_offline)).setText(getString(R.string.offline_hours, s.getOfflineHours()));
        ((TextView) root.findViewById(R.id.tv_stat_quests)).setText(String.valueOf(s.getQuestsCompleted()));

        LinearLayout row = root.findViewById(R.id.achievements_row);
        row.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = 0; i < 4 && i < data.achievements.size(); i++) {
            View tile = inflater.inflate(R.layout.item_achievement, row, false);
            AchievementAdapter.bind(tile, data.achievements.get(i), false);
            tile.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tile.setOnClickListener(v -> openAchievements());
            row.addView(tile);
        }

        View recentCard = root.findViewById(R.id.card_recent_win);
        TextView recentTitle = root.findViewById(R.id.tv_recent_title);
        TextView recentSub = root.findViewById(R.id.tv_recent_sub);
        ActivityItem win = data.recentWin;
        if (win == null) {
            recentTitle.setText(R.string.recent_win_empty);
            recentSub.setText("");
            recentCard.setOnClickListener(v -> ((MainActivity) requireActivity()).selectTab(MainActivity.TAB_EXPLORE));
        } else {
            recentTitle.setText(win.getQuestTitle());
            recentSub.setText(getString(R.string.recent_win_sub,
                    TimeFormat.day(win.getCreatedAt(), clock.instant(), clock.getZone()), win.getXpDelta()));
            recentCard.setOnClickListener(v -> Ui.openQuest(requireContext(), win.getQuestId()));
        }
    }

    private void goToWelcome() {
        Intent i = new Intent(requireContext(), WelcomeActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
    }

    private void logOut() {
        View button = root.findViewById(R.id.btn_logout);
        button.setEnabled(false);
        AppContainer c = TouchGrassApp.container(requireContext());
        tasks.add(Tasks.run(() -> {
            c.auth.logout();
            return Boolean.TRUE;
        }, new Tasks.Callback<Boolean>() {
            @Override public void onSuccess(Boolean ignored) { goToWelcome(); }

            @Override public void onError(ApiException error) { goToWelcome(); }
        }));
    }

    private void confirmDelete() {
        EditText password = new EditText(requireContext());
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setHint(R.string.password_hint);
        FrameLayout box = new FrameLayout(requireContext());
        int pad = Ui.dp(requireContext(), 20);
        box.setPadding(pad, 0, pad, 0);
        box.addView(password);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.delete_account_title)
                .setMessage(R.string.delete_account_message)
                .setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete_account_confirm, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String pw = password.getText().toString();
            if (pw.isEmpty()) {
                password.setError(getString(R.string.error_required));
                return;
            }
            v.setEnabled(false);
            AppContainer c = TouchGrassApp.container(requireContext());
            tasks.add(Tasks.run(() -> {
                c.auth.deleteAccount(pw);
                return Boolean.TRUE;
            }, new Tasks.Callback<Boolean>() {
                @Override public void onSuccess(Boolean ignored) {
                    dialog.dismiss();
                    Toast.makeText(requireContext(), R.string.account_deleted, Toast.LENGTH_LONG).show();
                    goToWelcome();
                }

                @Override public void onError(ApiException error) {
                    v.setEnabled(true);
                    password.setError(ErrorMessages.of(requireContext(), error));
                }
            }));
        }));
        dialog.show();
    }
}
