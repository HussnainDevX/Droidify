package com.hussainkhan.droidify.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.R;
import com.google.android.material.button.MaterialButton;
import com.hussainkhan.droidify.models.BuildRecord;
import com.hussainkhan.droidify.storage.FileManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class BuildHistoryAdapter extends RecyclerView.Adapter<BuildHistoryAdapter.VH> {

    public interface ActionListener {
        void onInstall(BuildRecord record);
        void onShare(BuildRecord record);
        void onExport(BuildRecord record);
        void onViewLogs(BuildRecord record);
        void onDelete(BuildRecord record);
    }

    private final List<BuildRecord> items;
    private final ActionListener listener;
    private final SimpleDateFormat fmt = new SimpleDateFormat("MMM dd, HH:mm", Locale.US);

    public BuildHistoryAdapter(List<BuildRecord> items, ActionListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_build_history, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        BuildRecord r = items.get(position);
        h.title.setText(r.projectName + " v" + r.versionName);
        h.sub.setText(r.getReadableType() + " • " + fmt.format(new Date(r.buildDate))
                + " • " + FileManager.formatSize(r.fileSizeBytes) + " • " + r.durationMs + "ms");
        h.status.setText(r.status);
        h.file.setText(r.outputFilename != null && !r.outputFilename.isEmpty() ? r.outputFilename : r.packageName);
        h.typeIcon.setImageResource(r.isAab() ? R.drawable.ic_aab : R.drawable.ic_apk);

        boolean ok = "SUCCESS".equals(r.status);
        h.status.setTextColor(ContextCompat.getColor(h.itemView.getContext(),
                ok ? R.color.droidify_success : R.color.droidify_error));

        h.btnInstall.setVisibility(ok && r.isApk() ? View.VISIBLE : View.GONE);
        h.btnShare.setVisibility(ok ? View.VISIBLE : View.GONE);
        h.btnExport.setVisibility(ok ? View.VISIBLE : View.GONE);

        h.btnInstall.setOnClickListener(v -> listener.onInstall(r));
        h.btnShare.setOnClickListener(v -> listener.onShare(r));
        h.btnExport.setOnClickListener(v -> listener.onExport(r));
        h.btnLogs.setOnClickListener(v -> listener.onViewLogs(r));
        h.btnDelete.setOnClickListener(v -> listener.onDelete(r));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView typeIcon;
        final TextView title, sub, status, file;
        final MaterialButton btnInstall, btnShare, btnExport, btnLogs;
        final ImageButton btnDelete;

        VH(@NonNull View v) {
            super(v);
            typeIcon = v.findViewById(R.id.ivBuildType);
            title = v.findViewById(R.id.tvBuildTitle);
            sub = v.findViewById(R.id.tvBuildSubtitle);
            status = v.findViewById(R.id.tvBuildStatus);
            file = v.findViewById(R.id.tvBuildFile);
            btnInstall = v.findViewById(R.id.btnBuildInstall);
            btnShare = v.findViewById(R.id.btnBuildShare);
            btnExport = v.findViewById(R.id.btnBuildExport);
            btnLogs = v.findViewById(R.id.btnBuildLogs);
            btnDelete = v.findViewById(R.id.btnBuildDelete);
        }
    }
}
