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
import com.touchgrass.app.model.AppNotification;

import java.util.List;

public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.Holder> {

    public interface OnNotificationClick {
        void onClick(AppNotification notification);
    }

    private final List<AppNotification> items;
    private final OnNotificationClick listener;

    public NotificationAdapter(List<AppNotification> items, OnNotificationClick listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_notification, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        AppNotification n = items.get(position);
        h.tile.setBackgroundResource(n.getTileRes());
        h.icon.setImageResource(n.getIconRes());
        h.icon.setImageTintList(ColorStateList.valueOf(
                ContextCompat.getColor(h.itemView.getContext(), n.getIconColorRes())));
        h.title.setText(n.getTitle());
        h.message.setText(n.getMessage());
        h.time.setText(n.getTime());
        h.dot.setVisibility(n.isRead() ? View.INVISIBLE : View.VISIBLE);
        h.itemView.setOnClickListener(v -> listener.onClick(n));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final View tile, dot;
        final ImageView icon;
        final TextView title, message, time;

        Holder(View v) {
            super(v);
            tile = v.findViewById(R.id.icon_tile);
            icon = v.findViewById(R.id.iv_icon);
            title = v.findViewById(R.id.tv_title);
            message = v.findViewById(R.id.tv_message);
            time = v.findViewById(R.id.tv_time);
            dot = v.findViewById(R.id.unread_dot);
        }
    }
}
