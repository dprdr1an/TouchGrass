package com.touchgrass.app.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.touchgrass.app.R;
import com.touchgrass.app.model.Place;

import java.util.ArrayList;
import java.util.List;

/** Place results; tapping one opens it in a maps app. */
public final class PlaceAdapter extends RecyclerView.Adapter<PlaceAdapter.Holder> {

    public interface Listener {
        void onOpen(Place place);
    }

    private final Listener listener;
    private final List<Place> items = new ArrayList<>();

    public PlaceAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setItems(List<Place> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_place, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        Place p = items.get(position);
        h.name.setText(p.getName());
        h.address.setText(p.getAddress() == null ? "" : p.getAddress());
        h.address.setVisibility(p.getAddress() == null ? View.GONE : View.VISIBLE);
        h.itemView.setContentDescription(h.itemView.getContext().getString(R.string.cd_open_place, p.getName()));
        h.itemView.setOnClickListener(v -> listener.onOpen(p));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView address;

        Holder(View v) {
            super(v);
            name = v.findViewById(R.id.tv_place_name);
            address = v.findViewById(R.id.tv_place_address);
        }
    }
}
