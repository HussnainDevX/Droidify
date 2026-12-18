package com.hussainkhan.droidify.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.R;
import com.google.android.material.button.MaterialButton;
import com.hussainkhan.droidify.models.ProjectFileItem;
import com.hussainkhan.droidify.storage.FileManager;

import java.util.List;

public class FileAdapter extends RecyclerView.Adapter<FileAdapter.VH> {

    public interface OnFileClickListener {
        void onFileClick(ProjectFileItem item);
        void onFileOptions(ProjectFileItem item, View anchor);
    }

    private final List<ProjectFileItem> items;
    private final OnFileClickListener listener;

    public FileAdapter(List<ProjectFileItem> items, OnFileClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_file, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        ProjectFileItem item = items.get(position);
        h.name.setText(item.name);
        if (item.isDirectory) {
            h.icon.setImageResource(R.drawable.ic_files);
            h.info.setText(item.childCount + " items • " + FileManager.formatSize(item.sizeBytes));
        } else {
            if ("png".equals(item.extension) || "jpg".equals(item.extension)
                    || "jpeg".equals(item.extension) || "webp".equals(item.extension)) {
                h.icon.setImageResource(R.drawable.ic_assets);
            } else if ("html".equals(item.extension) || "css".equals(item.extension) || "js".equals(item.extension)) {
                h.icon.setImageResource(R.drawable.ic_code);
            } else {
                h.icon.setImageResource(R.drawable.ic_docs);
            }
            h.info.setText(FileManager.formatSize(item.sizeBytes));
        }
        h.itemView.setOnClickListener(v -> listener.onFileClick(item));
        h.btnOptions.setOnClickListener(v -> listener.onFileOptions(item, v));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView name, info;
        final MaterialButton btnOptions;

        VH(@NonNull View v) {
            super(v);
            icon = v.findViewById(R.id.ivFileIcon);
            name = v.findViewById(R.id.tvFileName);
            info = v.findViewById(R.id.tvFileInfo);
            btnOptions = v.findViewById(R.id.btnFileAction);
        }
    }
}
