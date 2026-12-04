package com.touchgrass.app.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.touchgrass.app.R;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.util.Icons;
import com.touchgrass.app.util.Ui;

import java.util.ArrayList;
import java.util.List;

/** Photo cards for Home (horizontal carousel) and Explore (vertical list). Tap opens the quest. */
public class QuestCardAdapter extends RecyclerView.Adapter<QuestCardAdapter.Holder> {

    private final List<Quest> quests = new ArrayList<>();
    private final boolean carousel;

    public QuestCardAdapter(boolean carousel) {
        this.carousel = carousel;
    }

    public void setQuests(List<Quest> newQuests) {
        quests.clear();
        quests.addAll(newQuests);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_quest_card, parent, false);
        if (carousel) {
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            lp.width = Ui.dp(parent.getContext(), 272);
            v.setLayoutParams(lp);
            View photo = v.findViewById(R.id.photo_container);
            ViewGroup.LayoutParams plp = photo.getLayoutParams();
            plp.height = Ui.dp(parent.getContext(), 136);
            photo.setLayoutParams(plp);
        }
        Ui.clipToRoundedBackground(v);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        Quest q = quests.get(position);
        h.photo.setImageResource(Icons.questPhoto(q.getImageKey()));
        h.difficulty.setText(q.getDifficulty());
        h.xp.setText(q.getXpLabel());
        h.category.setText(q.getCategory());
        h.title.setText(q.getTitle());
        h.duration.setText(q.getDurationLabel());
        h.distance.setText(q.getDistance());
        h.itemView.setOnClickListener(v -> Ui.openQuest(v.getContext(), q.getId()));
    }

    @Override
    public int getItemCount() {
        return quests.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ImageView photo;
        final TextView difficulty, xp, category, title, duration, distance;

        Holder(View v) {
            super(v);
            photo = v.findViewById(R.id.iv_photo);
            difficulty = v.findViewById(R.id.tv_difficulty);
            xp = v.findViewById(R.id.tv_xp);
            category = v.findViewById(R.id.tv_category);
            title = v.findViewById(R.id.tv_title);
            duration = v.findViewById(R.id.tv_duration);
            distance = v.findViewById(R.id.tv_distance);
        }
    }
}
