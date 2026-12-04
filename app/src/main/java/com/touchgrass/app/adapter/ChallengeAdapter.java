package com.touchgrass.app.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.touchgrass.app.R;
import com.touchgrass.app.model.Challenge;
import com.touchgrass.app.util.Icons;
import com.touchgrass.app.util.ProgressText;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Community challenge cards (cover, timing, goal, joined count, your progress, join). */
public final class ChallengeAdapter extends RecyclerView.Adapter<ChallengeAdapter.Holder> {

    public interface Listener {
        void onOpen(Challenge challenge);

        void onJoin(Challenge challenge);
    }

    private final Listener listener;
    private final List<Challenge> items = new ArrayList<>();
    /** Challenge ids with a join request in flight (button disabled: no duplicate taps). */
    private final Set<String> pending = new HashSet<>();

    public ChallengeAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setItems(List<Challenge> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    public void setPending(String challengeId, boolean isPending) {
        if (isPending) pending.add(challengeId);
        else pending.remove(challengeId);
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(challengeId)) notifyItemChanged(i);
        }
    }

    public boolean isPending(String challengeId) {
        return pending.contains(challengeId);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_challenge, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        Challenge c = items.get(position);
        Clock clock = Clock.systemDefaultZone();
        String timing = ProgressText.challengeTiming(c, clock.instant(), clock.getZone());
        h.cover.setImageResource(Icons.challengeCover(c.getImageKey()));
        h.timing.setText(timing);
        h.title.setText(c.getTitle());
        h.goal.setText(c.getGoalLabel());
        h.participants.setText(ProgressText.participants(c.getParticipantsCount()));

        Challenge.Progress p = c.getProgress();
        if (c.isJoined() && p != null) {
            h.progressGroup.setVisibility(View.VISIBLE);
            h.progressText.setText(ProgressText.challengeProgress(c.getMetric(), p.current, p.target));
            h.progress.setProgress(Math.min(100, p.percent));
        } else {
            h.progressGroup.setVisibility(View.GONE);
        }

        boolean busy = pending.contains(c.getId());
        if (c.isJoined()) {
            h.join.setText(p != null && p.completed ? R.string.challenge_completed : R.string.challenge_view);
            h.join.setOnClickListener(v -> listener.onOpen(c));
            h.join.setEnabled(true);
        } else if (c.isEnded()) {
            h.join.setText(R.string.challenge_ended);
            h.join.setOnClickListener(null);
            h.join.setEnabled(false);
        } else {
            h.join.setText(busy ? R.string.challenge_joining : R.string.challenge_join);
            h.join.setEnabled(!busy);
            h.join.setOnClickListener(v -> {
                if (!pending.contains(c.getId())) listener.onJoin(c);
            });
        }
        h.join.setAlpha(h.join.isEnabled() ? 1f : 0.6f);
        h.itemView.setOnClickListener(v -> listener.onOpen(c));
        h.itemView.setContentDescription(c.getTitle() + ". " + timing + ". " + c.getGoalLabel() + ". "
                + ProgressText.participants(c.getParticipantsCount())
                + (c.isJoined() && p != null ? ". " + h.itemView.getContext().getString(R.string.cd_challenge_progress,
                ProgressText.challengeProgress(c.getMetric(), p.current, p.target)) : ""));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView cover;
        final TextView timing;
        final TextView title;
        final TextView goal;
        final TextView participants;
        final View progressGroup;
        final TextView progressText;
        final ProgressBar progress;
        final TextView join;

        Holder(View v) {
            super(v);
            cover = v.findViewById(R.id.iv_cover);
            timing = v.findViewById(R.id.tv_timing);
            title = v.findViewById(R.id.tv_challenge_title);
            goal = v.findViewById(R.id.tv_challenge_goal);
            participants = v.findViewById(R.id.tv_challenge_participants);
            progressGroup = v.findViewById(R.id.ll_challenge_progress);
            progressText = v.findViewById(R.id.tv_challenge_progress);
            progress = v.findViewById(R.id.pb_challenge);
            join = v.findViewById(R.id.btn_challenge_join);
        }
    }
}
