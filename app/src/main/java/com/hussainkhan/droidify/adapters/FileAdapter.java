package com.hussainkhan.droidify.adapters;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.R;
import com.hussainkhan.droidify.models.ProjectFileItem;
import com.hussainkhan.droidify.storage.FileManager;

import java.util.List;

public class FileAdapter extends RecyclerView.Adapter<FileAdapter.VH> {

    public interface OnFileClickListener {
        void onFileClick(ProjectFileItem item);
        void onFileOptions(ProjectFileItem item, View anchor);
    }

    private final List<ProjectFileItem> items;
    private final boolean compactEditorMode;
    private final OnFileClickListener listener;

    public FileAdapter(List<ProjectFileItem> items, OnFileClickListener listener) {
        this(items, false, listener);
    }

    public FileAdapter(List<ProjectFileItem> items, boolean compactEditorMode, OnFileClickListener listener) {
        this.items = items;
        this.compactEditorMode = compactEditorMode;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layoutId = compactEditorMode ? R.layout.item_editor_file : R.layout.item_file;
        View v = LayoutInflater.from(parent.getContext()).inflate(layoutId, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        ProjectFileItem item = items.get(position);
        h.name.setText(item.name);
        if (item.isDirectory) {
            h.icon.setImageResource(R.drawable.ic_files);
            h.info.setText(item.childCount + " items • " + FileManager.formatSize(item.sizeBytes));
            if (compactEditorMode) {
                h.icon.setColorFilter(ContextCompat.getColor(h.itemView.getContext(), R.color.droidify_secondary));
            }
        } else {
            if ("png".equals(item.extension) || "jpg".equals(item.extension)
                    || "jpeg".equals(item.extension) || "webp".equals(item.extension)
                    || "gif".equals(item.extension)) {
                h.icon.setImageResource(R.drawable.ic_assets);
                if (compactEditorMode) {
                    h.icon.setColorFilter(ContextCompat.getColor(h.itemView.getContext(), R.color.droidify_success));
                }
            } else if ("html".equals(item.extension) || "css".equals(item.extension)
                    || "js".equals(item.extension) || "json".equals(item.extension)
                    || "svg".equals(item.extension) || "xml".equals(item.extension)) {
                h.icon.setImageResource(R.drawable.ic_code);
                if (compactEditorMode) {
                    h.icon.setColorFilter(ContextCompat.getColor(h.itemView.getContext(), R.color.droidify_accent));
                }
            } else {
                h.icon.setImageResource(R.drawable.ic_docs);
                if (compactEditorMode) {
                    h.icon.setColorFilter(Color.parseColor("#94A3B8"));
                }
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
        final View btnOptions;

        VH(@NonNull View v) {
            super(v);
            icon = v.findViewById(R.id.ivFileIcon);
            name = v.findViewById(R.id.tvFileName);
            info = v.findViewById(R.id.tvFileInfo);
            btnOptions = v.findViewById(R.id.btnFileAction);
        }
    }
}
