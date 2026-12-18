package com.hussainkhan.droidify.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.hussainkhan.droidify.models.PermissionItem;
import com.hussainkhan.droidify.permissions.PermissionManager;

import java.util.List;
import java.util.Set;

public class PermissionAdapter extends RecyclerView.Adapter<PermissionAdapter.VH> {

    public interface Listener {
        void onToggle(PermissionItem item, boolean enabled);
        void onRequestRuntime(PermissionItem item);
    }

    private final List<PermissionItem> items;
    private final Set<String> enabledKeys;
    private final Listener listener;

    public PermissionAdapter(List<PermissionItem> items, Set<String> enabledKeys, Listener listener) {
        this.items = items;
        this.enabledKeys = enabledKeys;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_permission, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        PermissionItem item = items.get(position);
        Context ctx = h.itemView.getContext();
        h.category.setText(item.category.toUpperCase());
        h.title.setText(item.title);
        h.desc.setText(item.description);

        h.toggle.setOnCheckedChangeListener(null);
        h.toggle.setChecked(enabledKeys.contains(item.key));
        h.toggle.setOnCheckedChangeListener((b, isChecked) -> {
            if (isChecked) enabledKeys.add(item.key);
            else enabledKeys.remove(item.key);
            listener.onToggle(item, isChecked);
        });

        if (item.requiresRuntimePrompt && item.manifestPermissions.length > 0) {
            boolean granted = PermissionManager.isPermissionGranted(ctx, item.manifestPermissions[0]);
            h.status.setText("Android Status: " + (granted ? "Granted" : "Runtime prompt required"));
            h.btnRequest.setVisibility(View.VISIBLE);
            h.btnRequest.setText(granted ? "Granted" : "Test / Grant");
            h.btnRequest.setOnClickListener(v -> listener.onRequestRuntime(item));
        } else {
            h.status.setText(item.sensitiveNote);
            h.btnRequest.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView category, title, desc, status;
        final MaterialSwitch toggle;
        final MaterialButton btnRequest;

        VH(@NonNull View v) {
            super(v);
            category = v.findViewById(R.id.tvPermCategory);
            title = v.findViewById(R.id.tvPermTitle);
            desc = v.findViewById(R.id.tvPermDesc);
            status = v.findViewById(R.id.tvPermStatus);
            toggle = v.findViewById(R.id.switchPermission);
            btnRequest = v.findViewById(R.id.btnRequestRuntimePerm);
        }
    }
}
