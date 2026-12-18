package com.hussainkhan.droidify.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.R;

import java.util.List;

public class DashboardAdapter extends RecyclerView.Adapter<DashboardAdapter.VH> {

    public static class ToolCard {
        public final String id;
        public final String title;
        public final String subtitle;
        public final int iconRes;

        public ToolCard(String id, String title, String subtitle, int iconRes) {
            this.id = id;
            this.title = title;
            this.subtitle = subtitle;
            this.iconRes = iconRes;
        }
    }

    public interface OnToolClickListener {
        void onToolClick(ToolCard card);
    }

    private final List<ToolCard> items;
    private final OnToolClickListener listener;

    public DashboardAdapter(List<ToolCard> items, OnToolClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_dashboard_card, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        ToolCard c = items.get(position);
        h.title.setText(c.title);
        h.sub.setText(c.subtitle);
        h.icon.setImageResource(c.iconRes);
        h.itemView.setOnClickListener(v -> listener.onToolClick(c));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView title;
        final TextView sub;

        VH(@NonNull View v) {
            super(v);
            icon = v.findViewById(R.id.ivToolIcon);
            title = v.findViewById(R.id.tvToolTitle);
            sub = v.findViewById(R.id.tvToolSub);
        }
    }
}
