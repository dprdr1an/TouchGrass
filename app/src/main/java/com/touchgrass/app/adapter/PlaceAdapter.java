package com.touchgrass.app.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.touchgrass.app.R;
import com.touchgrass.app.model.Place;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Place results. Tapping a card selects it (the screen highlights and centres its map marker);
 * the "Open" button hands the place to a maps app. Both are separate, labelled touch targets so
 * TalkBack users can reach each one.
 */
public final class PlaceAdapter extends RecyclerView.Adapter<PlaceAdapter.Holder> {

    public interface Listener {
        void onSelect(Place place);

        void onOpen(Place place);
    }

    private final Listener listener;
    private final List<Place> items = new ArrayList<>();
    private String selectedId;

    public PlaceAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setItems(List<Place> list) {
        items.clear();
        items.addAll(list);
        selectedId = null;
        notifyDataSetChanged();
    }

    public List<Place> getItems() {
        return Collections.unmodifiableList(items);
    }

    /** Highlights one item (null for none). Returns its position, or -1. */
    public int setSelected(String placeId) {
        int old = indexOf(selectedId);
        selectedId = placeId;
        int now = indexOf(placeId);
        if (old >= 0) notifyItemChanged(old);
        if (now >= 0 && now != old) notifyItemChanged(now);
        return now;
    }

    public String getSelectedId() {
        return selectedId;
    }

    private int indexOf(String id) {
        if (id == null) return -1;
        for (int i = 0; i < items.size(); i++) {
            if (id.equals(items.get(i).getId())) return i;
        }
        return -1;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_place, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        Place p = items.get(position);
        Context ctx = h.itemView.getContext();
        boolean selected = p.getId() != null && p.getId().equals(selectedId);
        h.name.setText(p.getName());
        h.address.setText(p.getAddress() == null ? "" : p.getAddress());
        h.address.setVisibility(p.getAddress() == null ? View.GONE : View.VISIBLE);
        h.itemView.setBackgroundResource(selected ? R.drawable.bg_card_selected : R.drawable.bg_card_outline);
        h.itemView.setSelected(selected);
        h.select.setContentDescription(ctx.getString(
                selected ? R.string.cd_select_place_selected : R.string.cd_select_place, p.getName()));
        h.select.setOnClickListener(v -> listener.onSelect(p));
        h.open.setContentDescription(ctx.getString(R.string.cd_open_place, p.getName()));
        h.open.setOnClickListener(v -> listener.onOpen(p));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final View select;
        final TextView name;
        final TextView address;
        final View open;

        Holder(View v) {
            super(v);
            select = v.findViewById(R.id.place_select);
            name = v.findViewById(R.id.tv_place_name);
            address = v.findViewById(R.id.tv_place_address);
            open = v.findViewById(R.id.btn_place_open);
        }
    }
}
