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
import com.touchgrass.app.util.Icons;
import com.touchgrass.app.util.TimeFormat;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.Holder> {

    public interface OnNotificationClick {
        void onClick(AppNotification notification);
    }

    private final List<AppNotification> items = new ArrayList<>();
    private final OnNotificationClick listener;
    private final Clock clock;

    public NotificationAdapter(OnNotificationClick listener, Clock clock) {
        this.listener = listener;
        this.clock = clock;
    }

    public void setItems(List<AppNotification> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    /** Optimistically shows a notification as read while the server call runs. */
    public void markReadLocally(String id) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(id) && !items.get(i).isRead()) {
                items.set(i, items.get(i).asRead());
                notifyItemChanged(i);
            }
        }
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
        int[] style = Icons.notification(n.getType());
        h.tile.setBackgroundResource(style[1]);
        h.icon.setImageResource(style[0]);
        h.icon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(h.itemView.getContext(), style[2])));
        h.title.setText(n.getTitle());
        h.message.setText(n.getMessage());
        h.time.setText(TimeFormat.relative(n.getCreatedAt(), clock.instant(), clock.getZone()));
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
