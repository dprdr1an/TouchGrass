package com.touchgrass.app.util;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.touchgrass.app.R;
import com.touchgrass.app.TouchGrassApp;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.async.TaskScope;
import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.model.CheckInResult;
import com.touchgrass.app.ui.NotificationsActivity;
import com.touchgrass.app.ui.QuestDetailActivity;

import java.text.NumberFormat;
import java.util.Locale;

/** Small shared helpers so screens stay consistent. */
public final class Ui {

    private Ui() { }

    public static int dp(Context c, float dp) {
        return Math.round(dp * c.getResources().getDisplayMetrics().density);
    }

    public static String number(int n) {
        return NumberFormat.getIntegerInstance(Locale.US).format(n);
    }

    /** Clips a card's children (e.g. its photo) to the card's rounded corners. */
    public static void clipToRoundedBackground(View card) {
        card.setClipToOutline(true);
    }

    public static void openQuest(Context context, String questId) {
        Intent i = new Intent(context, QuestDetailActivity.class);
        i.putExtra(QuestDetailActivity.EXTRA_QUEST_ID, questId);
        context.startActivity(i);
    }

    /**
     * Wires the shared header bell: opens Notifications, and shows the dot when the server
     * reports unread notifications. Offline, the dot stays hidden rather than guessing.
     */
    public static void bindBell(View root, TaskScope scope) {
        View bell = root.findViewById(R.id.btn_bell);
        View dot = root.findViewById(R.id.bell_dot);
        bell.setOnClickListener(v ->
                v.getContext().startActivity(new Intent(v.getContext(), NotificationsActivity.class)));
        dot.setVisibility(View.GONE);
        scope.add(Tasks.run(() -> TouchGrassApp.container(root.getContext()).profile.unreadNotificationCount(),
                new Tasks.Callback<Integer>() {
                    @Override public void onSuccess(Integer unread) {
                        dot.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
                    }

                    @Override public void onError(ApiException error) {
                        dot.setVisibility(View.GONE);
                    }
                }));
    }

    /** Pill-shaped chip used for the Explore category row. */
    public static void styleChip(TextView chip, boolean selected) {
        Context c = chip.getContext();
        chip.setBackgroundResource(selected ? R.drawable.bg_chip_selected : R.drawable.bg_chip);
        chip.setTextColor(ContextCompat.getColor(c, selected ? R.color.white : R.color.text_primary));
        chip.setTypeface(ResourcesCompat.getFont(c, selected ? R.font.dmsans_bold : R.font.dmsans_medium));
    }

    /** Rounded-square chip with a check mark used on the Filters screen. */
    public static void styleFilterChip(TextView chip, boolean selected) {
        Context c = chip.getContext();
        chip.setBackgroundResource(selected ? R.drawable.bg_filter_chip_selected : R.drawable.bg_filter_chip);
        chip.setTypeface(ResourcesCompat.getFont(c, selected ? R.font.dmsans_bold : R.font.dmsans_regular));
        chip.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0,
                selected ? R.drawable.ic_check_small : 0, 0);
    }

    /** Celebrates a check-in using only what the server reported. */
    public static void showCheckInResult(Context context, CheckInResult result, Runnable onDone) {
        String title = result.getQuestTitle();
        StringBuilder message = new StringBuilder();
        if (result.isReplayed() && result.getXpAwarded() > 0) {
            // A retried check-in (e.g. the first response was lost): the server awarded nothing new.
            message.append(context.getString(R.string.check_in_replayed, title, result.getXpAwarded()));
        } else if (result.getXpAwarded() > 0) {
            message.append(context.getString(R.string.check_in_message, result.getXpAwarded(), title));
        } else {
            message.append(context.getString(R.string.check_in_no_xp, title));
        }
        if (result.isLeveledUp()) {
            message.append("\n\n").append(context.getString(R.string.level_up_message, result.getStats().getLevel()));
        }
        for (String badge : result.getUnlockedAchievementNames()) {
            message.append("\n\n").append(context.getString(R.string.badge_unlocked_message, badge));
        }
        new AlertDialog.Builder(context)
                .setTitle(R.string.check_in_title)
                .setMessage(message.toString())
                .setPositiveButton(R.string.nice, null)
                .setOnDismissListener(d -> {
                    if (onDone != null) onDone.run();
                })
                .show();
    }
}
