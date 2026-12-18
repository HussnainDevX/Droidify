package com.hussainkhan.droidify.adapters;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import com.hussainkhan.droidify.models.DroidifyProject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ProjectAdapter extends RecyclerView.Adapter<ProjectAdapter.VH> {

    public interface ProjectActionListener {
        void onOpenCode(DroidifyProject project);
        void onOpenPreview(DroidifyProject project);
        void onOpenBuild(DroidifyProject project);
        void onOpenMore(DroidifyProject project, View anchor);
    }

    private final List<DroidifyProject> items;
    private final ProjectActionListener listener;
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("MMM dd, yyyy", Locale.US);

    public ProjectAdapter(List<DroidifyProject> items, ProjectActionListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_project, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        DroidifyProject p = items.get(position);
        h.name.setText(p.name);
        h.pkg.setText(p.packageName);
        h.status.setText(p.status);
        h.meta.setText("v" + p.versionName + " • " + dateFmt.format(new Date(p.updatedAt)));

        if ("Ready".equals(p.status) || "Built".equals(p.status)) {
            h.status.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.droidify_success));
        } else {
            h.status.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.droidify_primary));
        }

        if (p.iconPath != null && !p.iconPath.isEmpty() && new File(p.iconPath).exists()) {
            Bitmap bmp = BitmapFactory.decodeFile(p.iconPath);
            if (bmp != null) {
                h.icon.setImageBitmap(bmp);
            } else {
                h.icon.setImageResource(R.drawable.ic_droidify_bot);
            }
        } else {
            h.icon.setImageResource(R.drawable.ic_droidify_bot);
        }

        h.itemView.setOnClickListener(v -> listener.onOpenCode(p));
        h.btnCode.setOnClickListener(v -> listener.onOpenCode(p));
        h.btnPreview.setOnClickListener(v -> listener.onOpenPreview(p));
        h.btnBuild.setOnClickListener(v -> listener.onOpenBuild(p));
        h.btnMore.setOnClickListener(v -> listener.onOpenMore(p, v));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView name, pkg, status, meta;
        final MaterialButton btnCode, btnPreview, btnBuild;
        final ImageButton btnMore;

        VH(@NonNull View v) {
            super(v);
            icon = v.findViewById(R.id.ivProjectIcon);
            name = v.findViewById(R.id.tvProjName);
            pkg = v.findViewById(R.id.tvProjPkg);
            status = v.findViewById(R.id.tvProjStatus);
            meta = v.findViewById(R.id.tvProjMeta);
            btnCode = v.findViewById(R.id.btnQuickCode);
            btnPreview = v.findViewById(R.id.btnQuickPreview);
            btnBuild = v.findViewById(R.id.btnQuickBuild);
            btnMore = v.findViewById(R.id.btnProjectMore);
        }
    }
}
