package com.hussainkhan.droidify.fragments;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.R;
import com.example.databinding.FragmentHomeBinding;
import com.hussainkhan.droidify.activities.AppConfigActivity;
import com.hussainkhan.droidify.activities.AssetsManagerActivity;
import com.hussainkhan.droidify.activities.BuildCenterActivity;
import com.hussainkhan.droidify.activities.BuildHistoryActivity;
import com.hussainkhan.droidify.activities.CodeEditorActivity;
import com.hussainkhan.droidify.activities.CreateProjectActivity;
import com.hussainkhan.droidify.activities.DocumentationActivity;
import com.hussainkhan.droidify.activities.ImportProjectActivity;
import com.hussainkhan.droidify.activities.MainActivity;
import com.hussainkhan.droidify.activities.PermissionManagerActivity;
import com.hussainkhan.droidify.activities.SettingsActivity;
import com.hussainkhan.droidify.activities.SigningManagerActivity;
import com.hussainkhan.droidify.activities.TemplatesActivity;
import com.hussainkhan.droidify.activities.WebPreviewActivity;
import com.hussainkhan.droidify.adapters.DashboardAdapter;
import com.hussainkhan.droidify.adapters.ProjectAdapter;
import com.hussainkhan.droidify.database.ProjectDatabase;
import com.hussainkhan.droidify.managers.ProjectManager;
import com.hussainkhan.droidify.models.BuildRecord;
import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.storage.FileManager;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private ProjectDatabase db;
    private ProjectManager projectManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        db = ProjectDatabase.getInstance(requireContext());
        projectManager = new ProjectManager(requireContext());

        binding.btnHeaderSettings.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), SettingsActivity.class)));

        binding.btnNotifications.setOnClickListener(v -> showBuildNotificationsDialog());

        binding.btnHeroCreate.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CreateProjectActivity.class)));

        binding.btnHeroImport.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ImportProjectActivity.class)));

        binding.btnSeeAllProjects.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).switchTab(R.id.nav_projects);
            }
        });

        setupDashboardCards();
        binding.rvRecentProjects.setLayoutManager(new LinearLayoutManager(requireContext()));
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshDashboardData();
    }

    private void setupDashboardCards() {
        int span = getResources().getConfiguration().screenWidthDp >= 600 ? 3 : 2;
        binding.rvDashboardTools.setLayoutManager(new GridLayoutManager(requireContext(), span));

        List<DashboardAdapter.ToolCard> cards = new ArrayList<>();
        cards.add(new DashboardAdapter.ToolCard("create", "Create New Project", "Start HTML App", R.drawable.ic_add));
        cards.add(new DashboardAdapter.ToolCard("import", "Import HTML Project", "ZIP / Folder / Files", R.drawable.ic_import));
        cards.add(new DashboardAdapter.ToolCard("projects", "My Projects", "Manage Workspace", R.drawable.ic_projects));
        cards.add(new DashboardAdapter.ToolCard("files", "File Manager", "Code & Directories", R.drawable.ic_files));
        cards.add(new DashboardAdapter.ToolCard("assets", "Assets Manager", "Images, SVG & Fonts", R.drawable.ic_assets));
        cards.add(new DashboardAdapter.ToolCard("build_apk", "Build APK", "Debug & Signed APK", R.drawable.ic_apk));
        cards.add(new DashboardAdapter.ToolCard("build_aab", "Build AAB", "Play Store Bundle", R.drawable.ic_aab));
        cards.add(new DashboardAdapter.ToolCard("signing", "Signing Manager", "Keystores & SHA-256", R.drawable.ic_key));
        cards.add(new DashboardAdapter.ToolCard("templates", "Templates", "Starter Web Apps", R.drawable.ic_templates));
        cards.add(new DashboardAdapter.ToolCard("history", "Build History", "Logs & Artifacts", R.drawable.ic_history));
        cards.add(new DashboardAdapter.ToolCard("docs", "Documentation", "Offline Guides", R.drawable.ic_docs));
        cards.add(new DashboardAdapter.ToolCard("settings", "Settings", "SDK & Preferences", R.drawable.ic_settings));

        binding.rvDashboardTools.setAdapter(new DashboardAdapter(cards, card -> {
            switch (card.id) {
                case "create":
                    startActivity(new Intent(requireContext(), CreateProjectActivity.class));
                    break;
                case "import":
                    startActivity(new Intent(requireContext(), ImportProjectActivity.class));
                    break;
                case "projects":
                    if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).switchTab(R.id.nav_projects);
                    break;
                case "files":
                    if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).switchTab(R.id.nav_files);
                    break;
                case "assets":
                    startActivity(new Intent(requireContext(), AssetsManagerActivity.class));
                    break;
                case "build_apk": {
                    Intent i = new Intent(requireContext(), BuildCenterActivity.class);
                    i.putExtra("mode", "APK");
                    startActivity(i);
                    break;
                }
                case "build_aab": {
                    Intent i = new Intent(requireContext(), BuildCenterActivity.class);
                    i.putExtra("mode", "AAB");
                    startActivity(i);
                    break;
                }
                case "signing":
                    startActivity(new Intent(requireContext(), SigningManagerActivity.class));
                    break;
                case "templates":
                    startActivity(new Intent(requireContext(), TemplatesActivity.class));
                    break;
                case "history":
                    startActivity(new Intent(requireContext(), BuildHistoryActivity.class));
                    break;
                case "docs":
                    startActivity(new Intent(requireContext(), DocumentationActivity.class));
                    break;
                case "settings":
                    startActivity(new Intent(requireContext(), SettingsActivity.class));
                    break;
            }
        }));
    }

    private void refreshDashboardData() {
        binding.tvStatProjects.setText(String.valueOf(db.getTotalProjectsCount()));
        binding.tvStatSuccessBuilds.setText(String.valueOf(db.getSuccessfulBuildsCount()));
        binding.tvStatFailedBuilds.setText(String.valueOf(db.getFailedBuildsCount()));

        List<DroidifyProject> all = db.getAllProjects();
        List<DroidifyProject> recent = all.size() > 5 ? all.subList(0, 5) : all;
        binding.emptyRecentCard.setVisibility(recent.isEmpty() ? View.VISIBLE : View.GONE);
        binding.rvRecentProjects.setVisibility(recent.isEmpty() ? View.GONE : View.VISIBLE);
        binding.rvRecentProjects.setAdapter(new ProjectAdapter(recent, new ProjectAdapter.ProjectActionListener() {
            @Override
            public void onOpenCode(DroidifyProject project) {
                Intent i = new Intent(requireContext(), CodeEditorActivity.class);
                i.putExtra("project_id", project.id);
                startActivity(i);
            }

            @Override
            public void onOpenPreview(DroidifyProject project) {
                Intent i = new Intent(requireContext(), WebPreviewActivity.class);
                i.putExtra("project_id", project.id);
                startActivity(i);
            }

            @Override
            public void onOpenBuild(DroidifyProject project) {
                Intent i = new Intent(requireContext(), BuildCenterActivity.class);
                i.putExtra("project_id", project.id);
                startActivity(i);
            }

            @Override
            public void onOpenMore(DroidifyProject project, View anchor) {
                showProjectMenu(project, anchor);
            }
        }));
    }

    private void showProjectMenu(DroidifyProject project, View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add("App Configuration");
        menu.getMenu().add("Permission Manager");
        menu.getMenu().add("Duplicate Project");
        menu.getMenu().add("Backup Project (.zip)");
        menu.getMenu().add("Delete Project");
        menu.setOnMenuItemClickListener(item -> {
            String t = item.getTitle().toString();
            if ("App Configuration".equals(t)) {
                Intent i = new Intent(requireContext(), AppConfigActivity.class);
                i.putExtra("project_id", project.id);
                startActivity(i);
            } else if ("Permission Manager".equals(t)) {
                Intent i = new Intent(requireContext(), PermissionManagerActivity.class);
                i.putExtra("project_id", project.id);
                startActivity(i);
            } else if ("Duplicate Project".equals(t)) {
                try {
                    projectManager.duplicateProject(project);
                    refreshDashboardData();
                    Toast.makeText(requireContext(), "Project duplicated.", Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Toast.makeText(requireContext(), e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            } else if ("Backup Project (.zip)".equals(t)) {
                try {
                    File out = new File(new FileManager(requireContext()).getBuildsRoot(), project.name + "_backup.zip");
                    projectManager.exportProjectBackup(project, out);
                    Toast.makeText(requireContext(), "Backup saved: " + out.getName(), Toast.LENGTH_LONG).show();
                } catch (Exception e) {
                    Toast.makeText(requireContext(), e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            } else if ("Delete Project".equals(t)) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Delete " + project.name + "?")
                        .setMessage("This removes all local files for this project.")
                        .setPositiveButton("Delete", (d, w) -> {
                            projectManager.deleteProject(project);
                            refreshDashboardData();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
            return true;
        });
        menu.show();
    }

    private void showBuildNotificationsDialog() {
        List<BuildRecord> builds = db.getAllBuilds();
        if (builds.isEmpty()) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Notifications")
                    .setMessage("No recent build notifications yet. Start an offline APK or AAB build to see status updates.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        StringBuilder sb = new StringBuilder();
        int limit = Math.min(5, builds.size());
        for (int i = 0; i < limit; i++) {
            BuildRecord b = builds.get(i);
            sb.append("• ").append(b.projectName).append(" (").append(b.getReadableType())
                    .append("): ").append(b.status).append("\n");
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("Recent Build Activity")
                .setMessage(sb.toString().trim())
                .setPositiveButton("View Build History", (d, w) ->
                        startActivity(new Intent(requireContext(), BuildHistoryActivity.class)))
                .setNegativeButton("Close", null)
                .show();
    }
}
