package com.touchgrass.app.adapter;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.touchgrass.app.R;
import com.touchgrass.app.model.Achievement;
import com.touchgrass.app.util.Icons;

import java.util.List;

/** Badge grid on the Achievements screen. Also used to bind single tiles on Profile. */
public class AchievementAdapter extends RecyclerView.Adapter<AchievementAdapter.Holder> {

    private final List<Achievement> items = new java.util.ArrayList<>();

    public void setItems(List<Achievement> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_achievement, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        bind(h.itemView, items.get(position), true);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    /** Fills an inflated item_achievement view. */
    public static void bind(View v, Achievement a, boolean showDescription) {
        View tile = v.findViewById(R.id.tile);
        ImageView icon = v.findViewById(R.id.iv_icon);
        ImageView lock = v.findViewById(R.id.iv_lock);
        TextView name = v.findViewById(R.id.tv_name);
        TextView desc = v.findViewById(R.id.tv_desc);

        icon.setImageResource(Icons.achievement(a.getIconKey()));
        name.setText(a.getName());
        desc.setText(a.getDescription());
        desc.setVisibility(showDescription ? View.VISIBLE : View.GONE);

        boolean unlocked = a.isUnlocked();
        tile.setBackgroundResource(unlocked ? R.drawable.bg_achievement : R.drawable.bg_achievement_locked);
        icon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(v.getContext(),
                unlocked ? R.color.green : R.color.text_muted)));
        lock.setVisibility(unlocked ? View.GONE : View.VISIBLE);
        name.setTextColor(ContextCompat.getColor(v.getContext(),
                unlocked ? R.color.text_primary : R.color.text_muted));
        v.setContentDescription(unlocked ? a.getName()
                : v.getContext().getString(R.string.achievement_locked, a.getName()));
    }

    static class Holder extends RecyclerView.ViewHolder {
        Holder(View v) {
            super(v);
        }
    }
}
