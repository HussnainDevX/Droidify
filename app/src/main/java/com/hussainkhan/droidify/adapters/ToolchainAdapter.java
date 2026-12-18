package com.hussainkhan.droidify.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.R;
import com.hussainkhan.droidify.builders.OfflineToolchainManager;

import java.util.List;

public class ToolchainAdapter extends RecyclerView.Adapter<ToolchainAdapter.VH> {

    private final List<OfflineToolchainManager.ToolchainComponent> items;

    public ToolchainAdapter(List<OfflineToolchainManager.ToolchainComponent> items) {
        this.items = items;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_toolchain, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        OfflineToolchainManager.ToolchainComponent c = items.get(position);
        h.name.setText(c.name);
        h.version.setText(c.version);
        h.status.setText(c.status);
        h.detail.setText(c.detail);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView name, version, status, detail;

        VH(@NonNull View v) {
            super(v);
            name = v.findViewById(R.id.tvToolName);
            version = v.findViewById(R.id.tvToolVersion);
            status = v.findViewById(R.id.tvToolStatus);
            detail = v.findViewById(R.id.tvToolDetail);
        }
    }
}
