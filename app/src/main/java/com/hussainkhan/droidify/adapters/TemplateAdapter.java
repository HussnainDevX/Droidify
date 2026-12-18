package com.hussainkhan.droidify.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.R;
import com.google.android.material.button.MaterialButton;
import com.hussainkhan.droidify.models.TemplateItem;

import java.util.List;

public class TemplateAdapter extends RecyclerView.Adapter<TemplateAdapter.VH> {

    public interface OnTemplateSelect {
        void onUseTemplate(TemplateItem item);
    }

    private final List<TemplateItem> items;
    private final OnTemplateSelect listener;

    public TemplateAdapter(List<TemplateItem> items, OnTemplateSelect listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_template, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        TemplateItem item = items.get(position);
        h.cat.setText(item.category);
        h.badge.setText(item.badgeText);
        h.title.setText(item.title);
        h.desc.setText(item.subtitle);
        h.btnUse.setOnClickListener(v -> listener.onUseTemplate(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView cat, badge, title, desc;
        final MaterialButton btnUse;

        VH(@NonNull View v) {
            super(v);
            cat = v.findViewById(R.id.tvTplCategory);
            badge = v.findViewById(R.id.tvTplBadge);
            title = v.findViewById(R.id.tvTplTitle);
            desc = v.findViewById(R.id.tvTplDesc);
            btnUse = v.findViewById(R.id.btnUseTemplate);
        }
    }
}
