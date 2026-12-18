package com.hussainkhan.droidify.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.R;
import com.hussainkhan.droidify.utils.ValidationUtils;

import java.util.List;

public class ChecklistAdapter extends RecyclerView.Adapter<ChecklistAdapter.VH> {

    private final List<ValidationUtils.ChecklistItem> items;

    public ChecklistAdapter(List<ValidationUtils.ChecklistItem> items) {
        this.items = items;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_checklist, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        ValidationUtils.ChecklistItem item = items.get(position);
        h.title.setText(item.title);
        h.detail.setText(item.detail);
        h.icon.setImageResource(item.passed ? R.drawable.ic_check_circle : R.drawable.ic_error_circle);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView title, detail;

        VH(@NonNull View v) {
            super(v);
            icon = v.findViewById(R.id.ivCheckIcon);
            title = v.findViewById(R.id.tvCheckTitle);
            detail = v.findViewById(R.id.tvCheckDetail);
        }
    }
}
