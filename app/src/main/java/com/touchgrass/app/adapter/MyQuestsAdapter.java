package com.touchgrass.app.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.touchgrass.app.R;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.model.UserQuest;
import com.touchgrass.app.util.Icons;
import com.touchgrass.app.util.TimeFormat;
import com.touchgrass.app.util.Ui;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Rows for the My Quests tabs. In the Active tab the most urgent quest (the server sorts active
 * quests by deadline) is a large "in progress" card with a Check In button. Everything else
 * uses the compact row.
 */
public class MyQuestsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface OnCheckInListener {
        void onCheckIn(UserQuest userQuest);
    }

    private static final int TYPE_FEATURED = 0;
    private static final int TYPE_COMPACT = 1;

    private final List<UserQuest> items = new ArrayList<>();
    private final Set<String> pending = new HashSet<>();
    private final OnCheckInListener checkInListener;
    private final Clock clock;
    private String status = UserQuest.ACTIVE;

    public MyQuestsAdapter(OnCheckInListener listener, Clock clock) {
        this.checkInListener = listener;
        this.clock = clock;
    }

    public void show(String tabStatus, List<UserQuest> list) {
        status = tabStatus;
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    /** Marks a check-in as in flight (button disabled) or done. */
    public void setPending(String userQuestId, boolean inFlight) {
        if (inFlight) pending.add(userQuestId);
        else pending.remove(userQuestId);
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return (UserQuest.ACTIVE.equals(status) && position == 0) ? TYPE_FEATURED : TYPE_COMPACT;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_FEATURED) {
            View v = inf.inflate(R.layout.item_active_featured, parent, false);
            Ui.clipToRoundedBackground(v);
            return new FeaturedHolder(v);
        }
        return new CompactHolder(inf.inflate(R.layout.item_quest_compact, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        UserQuest uq = items.get(position);
        Quest q = uq.getQuest();
        Instant now = clock.instant();
        ZoneId zone = clock.getZone();
        holder.itemView.setOnClickListener(v -> Ui.openQuest(v.getContext(), q.getId()));

        if (holder instanceof FeaturedHolder) {
            FeaturedHolder h = (FeaturedHolder) holder;
            h.photo.setImageResource(Icons.questPhoto(q.getImageKey()));
            h.category.setText(q.getCategory());
            h.xp.setText(q.getXpLabel());
            h.title.setText(q.getTitle());
            h.deadline.setText(h.itemView.getContext().getString(R.string.check_in_by,
                    TimeFormat.deadline(uq.getDueAt(), now, zone)));
            h.progress.setProgress(TimeFormat.elapsedPercent(uq.getAcceptedAt(), uq.getDueAt(), now));
            boolean busy = pending.contains(uq.getId());
            h.checkIn.setEnabled(!busy);
            h.checkIn.setAlpha(busy ? 0.6f : 1f);
            h.checkIn.setOnClickListener(v -> {
                if (!pending.contains(uq.getId())) checkInListener.onCheckIn(uq);
            });
            return;
        }

        CompactHolder h = (CompactHolder) holder;
        h.category.setText(q.getCategory());
        h.title.setText(q.getTitle());
        h.duration.setText(q.getDurationLabel());
        h.distance.setText(q.getDistance());

        int primary = ContextCompat.getColor(h.itemView.getContext(), R.color.text_primary);
        int muted = ContextCompat.getColor(h.itemView.getContext(), R.color.text_muted);
        int green = ContextCompat.getColor(h.itemView.getContext(), R.color.green);

        switch (uq.getStatus()) {
            case UserQuest.COMPLETED: {
                int xp = uq.getXpAwarded() == null ? 0 : uq.getXpAwarded();
                h.meta.setVisibility(View.GONE);
                h.status.setVisibility(View.VISIBLE);
                h.status.setText(h.itemView.getContext().getString(R.string.completed_when,
                        TimeFormat.day(uq.getCompletedAt(), now, zone)));
                h.status.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.text_secondary));
                h.done.setVisibility(View.VISIBLE);
                h.xp.setText("+" + xp + " XP");
                h.title.setTextColor(primary);
                h.xp.setTextColor(xp > 0 ? green : muted);
                h.itemView.setAlpha(1f);
                break;
            }
            case UserQuest.EXPIRED:
                h.meta.setVisibility(View.GONE);
                h.status.setVisibility(View.VISIBLE);
                h.status.setText(h.itemView.getContext().getString(R.string.expired_when,
                        TimeFormat.day(uq.getExpiredAt(), now, zone)));
                h.status.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.orange_dark));
                h.done.setVisibility(View.GONE);
                h.xp.setText(q.getXpLabel());
                h.title.setTextColor(muted);
                h.xp.setTextColor(muted);
                h.itemView.setAlpha(0.85f);
                break;
            default:
                h.meta.setVisibility(View.VISIBLE);
                h.status.setVisibility(View.VISIBLE);
                h.status.setText(h.itemView.getContext().getString(R.string.up_next_due,
                        TimeFormat.deadline(uq.getDueAt(), now, zone)));
                h.status.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.text_secondary));
                h.done.setVisibility(View.GONE);
                h.xp.setText(q.getXpLabel());
                h.title.setTextColor(primary);
                h.xp.setTextColor(green);
                h.itemView.setAlpha(1f);
                break;
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class FeaturedHolder extends RecyclerView.ViewHolder {
        final ImageView photo;
        final TextView category, xp, title, deadline;
        final ProgressBar progress;
        final View checkIn;

        FeaturedHolder(View v) {
            super(v);
            photo = v.findViewById(R.id.iv_photo);
            category = v.findViewById(R.id.tv_category);
            xp = v.findViewById(R.id.tv_xp);
            title = v.findViewById(R.id.tv_title);
            deadline = v.findViewById(R.id.tv_deadline);
            progress = v.findViewById(R.id.progress_quest);
            checkIn = v.findViewById(R.id.btn_check_in);
        }
    }

    static class CompactHolder extends RecyclerView.ViewHolder {
        final TextView category, title, duration, distance, status, xp;
        final View meta, done;

        CompactHolder(View v) {
            super(v);
            category = v.findViewById(R.id.tv_category);
            title = v.findViewById(R.id.tv_title);
            duration = v.findViewById(R.id.tv_duration);
            distance = v.findViewById(R.id.tv_distance);
            status = v.findViewById(R.id.tv_status);
            xp = v.findViewById(R.id.tv_xp);
            meta = v.findViewById(R.id.row_meta);
            done = v.findViewById(R.id.badge_done);
        }
    }
}
