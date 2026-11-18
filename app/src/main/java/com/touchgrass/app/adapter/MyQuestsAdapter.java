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
import com.touchgrass.app.data.DataRepository;
import com.touchgrass.app.model.HistoryEntry;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.util.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Rows for the My Quests tabs. In the Active tab the first quest is shown as a large
 * "in progress" card with a Check In button; everything else uses the compact row.
 */
public class MyQuestsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public enum Mode { ACTIVE, COMPLETED, EXPIRED }

    public interface OnCheckInListener {
        void onCheckIn(Quest quest);
    }

    private static final int TYPE_FEATURED = 0;
    private static final int TYPE_COMPACT = 1;

    private final List<Quest> quests = new ArrayList<>();
    private final List<String> whenLabels = new ArrayList<>();
    private Mode mode = Mode.ACTIVE;
    private final OnCheckInListener checkInListener;

    public MyQuestsAdapter(OnCheckInListener listener) {
        this.checkInListener = listener;
    }

    public void showActive(List<Quest> active) {
        mode = Mode.ACTIVE;
        quests.clear();
        whenLabels.clear();
        quests.addAll(active);
        notifyDataSetChanged();
    }

    public void showHistory(List<HistoryEntry> entries, Mode historyMode) {
        mode = historyMode;
        quests.clear();
        whenLabels.clear();
        DataRepository repo = DataRepository.get();
        for (HistoryEntry e : entries) {
            quests.add(repo.getQuest(e.getQuestId()));
            whenLabels.add(e.getWhenLabel());
        }
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return (mode == Mode.ACTIVE && position == 0) ? TYPE_FEATURED : TYPE_COMPACT;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        View v;
        if (viewType == TYPE_FEATURED) {
            v = inf.inflate(R.layout.item_active_featured, parent, false);
            Ui.clipToRoundedBackground(v);
            return new FeaturedHolder(v);
        }
        v = inf.inflate(R.layout.item_quest_compact, parent, false);
        return new CompactHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Quest q = quests.get(position);
        holder.itemView.setOnClickListener(v -> Ui.openQuest(v.getContext(), q.getId()));

        if (holder instanceof FeaturedHolder) {
            FeaturedHolder h = (FeaturedHolder) holder;
            h.photo.setImageResource(q.getImageRes());
            h.category.setText(q.getCategory());
            h.xp.setText(q.getXpLabel());
            h.title.setText(q.getTitle());
            String deadline = q.getDeadline().replace("Today, ", "");
            h.deadline.setText(h.itemView.getContext().getString(R.string.check_in_by, deadline));
            h.progress.setProgress(72);
            h.checkIn.setOnClickListener(v -> checkInListener.onCheckIn(q));
            return;
        }

        CompactHolder h = (CompactHolder) holder;
        h.category.setText(q.getCategory());
        h.title.setText(q.getTitle());
        h.xp.setText(q.getXpLabel());
        h.duration.setText(q.getDurationLabel());
        h.distance.setText(q.getDistance());

        int primary = ContextCompat.getColor(h.itemView.getContext(), R.color.text_primary);
        int muted = ContextCompat.getColor(h.itemView.getContext(), R.color.text_muted);
        int green = ContextCompat.getColor(h.itemView.getContext(), R.color.green);

        switch (mode) {
            case COMPLETED:
                h.meta.setVisibility(View.GONE);
                h.status.setVisibility(View.VISIBLE);
                h.status.setText(h.itemView.getContext()
                        .getString(R.string.completed_when, whenLabels.get(position)));
                h.status.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.text_secondary));
                h.done.setVisibility(View.VISIBLE);
                h.title.setTextColor(primary);
                h.xp.setTextColor(green);
                h.itemView.setAlpha(1f);
                break;
            case EXPIRED:
                h.meta.setVisibility(View.GONE);
                h.status.setVisibility(View.VISIBLE);
                h.status.setText(whenLabels.get(position));
                h.status.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.orange_dark));
                h.done.setVisibility(View.GONE);
                h.title.setTextColor(muted);
                h.xp.setTextColor(muted);
                h.itemView.setAlpha(0.85f);
                break;
            default:
                h.meta.setVisibility(View.VISIBLE);
                h.status.setVisibility(View.GONE);
                h.done.setVisibility(View.GONE);
                h.title.setTextColor(primary);
                h.xp.setTextColor(green);
                h.itemView.setAlpha(1f);
                break;
        }
    }

    @Override
    public int getItemCount() {
        return quests.size();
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
