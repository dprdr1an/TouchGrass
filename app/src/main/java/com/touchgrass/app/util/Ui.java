package com.touchgrass.app.util;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.touchgrass.app.R;
import com.touchgrass.app.data.DataRepository;
import com.touchgrass.app.model.Quest;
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

    /** Wires the shared header bell: opens Notifications and shows the dot when unread. */
    public static void bindBell(View root) {
        View bell = root.findViewById(R.id.btn_bell);
        View dot = root.findViewById(R.id.bell_dot);
        dot.setVisibility(DataRepository.get().hasUnread() ? View.VISIBLE : View.GONE);
        bell.setOnClickListener(v ->
                v.getContext().startActivity(new Intent(v.getContext(), NotificationsActivity.class)));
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

    /**
     * Completes the quest, then celebrates with a dialog.
     * @param onDone runs after the dialog closes (refresh the screen there).
     */
    public static void checkIn(Activity activity, Quest quest, Runnable onDone) {
        DataRepository repo = DataRepository.get();
        boolean levelUp = repo.checkIn(quest.getId());
        String message = activity.getString(R.string.check_in_message, quest.getXp(), quest.getTitle());
        if (levelUp) {
            message += "\n\n" + activity.getString(R.string.level_up_message, repo.getLevel());
        }
        new AlertDialog.Builder(activity)
                .setTitle(R.string.check_in_title)
                .setMessage(message)
                .setPositiveButton(R.string.nice, null)
                .setOnDismissListener(d -> {
                    if (onDone != null) onDone.run();
                })
                .show();
    }
}
